"""范围越权的前置识别。

问题：用户问「江西兰宝有多少库存」，而他只有千途通的数据权限。
如果只靠 SQL 注入，结果是 0 行 —— 用户会以为「这家货主没库存」，这是误导。

正确做法：在生成之前就把「问句里点了名的货主/仓库」和「你的权限范围」比一次，
不匹配就明确拒绝。这不是安全需要（注入已经挡住了），是**表达准确**的需要。
"""

from __future__ import annotations

import time
from dataclasses import dataclass

from app import db
from app.nl2sql.scope import Principal

_TTL = 60.0
_cache: dict[str, tuple[float, list[tuple[str, str]]]] = {}


def _load(sql: str, key: str) -> list[tuple[str, str]]:
    now = time.time()
    hit = _cache.get(key)
    if hit and now - hit[0] < _TTL:
        return hit[1]
    try:
        res = db.execute_readonly(sql, max_rows=500)
        rows = [(str(r["id"]), str(r["name"])) for r in res.rows]
    except Exception:
        rows = []
    _cache[key] = (now, rows)
    return rows


def owners() -> list[tuple[str, str]]:
    return _load("SELECT id, owner_name AS name FROM wms_cargo_owners", "owners")


def warehouses() -> list[tuple[str, str]]:
    return _load("SELECT id, warehouse_name AS name FROM wms_warehouses", "warehouses")


@dataclass
class ScopeViolation:
    dim: str
    name: str
    allowed: list[str]


def detect(question: str, principal: Principal) -> ScopeViolation | None:
    if principal.owner_unrestricted and principal.warehouse_unrestricted:
        return None

    allowed_owners = {str(o) for o in principal.owner_ids}
    if not principal.owner_unrestricted:
        for oid, name in owners():
            if name and name in question and oid not in allowed_owners:
                allowed_names = [n for i, n in owners() if i in allowed_owners]
                return ScopeViolation(dim="owner", name=name, allowed=allowed_names)

    allowed_wh = {str(w) for w in principal.warehouse_ids}
    if not principal.warehouse_unrestricted:
        for wid, name in warehouses():
            if name and name in question and wid not in allowed_wh:
                allowed_names = [n for i, n in warehouses() if i in allowed_wh]
                return ScopeViolation(dim="warehouse", name=name, allowed=allowed_names)

    return None
