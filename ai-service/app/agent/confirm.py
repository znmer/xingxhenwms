"""写操作的确认与执行。

安全设计（三道）：
  1. 默认关闭（AI_ALLOW_WRITE=false），未开启时 Agent 只能出建议；
  2. 执行前必须换到一个一次性 token（10 分钟有效、只能用一次），由人工在前端点击；
  3. 真正的写入走 WMS 自己的接口，状态机、事务、流水仍由 WMS 负责 —— AI 不能绕过业务规则。
"""

from __future__ import annotations

import time
import uuid
from dataclasses import dataclass

from app import db
from app.wms_client import WmsError, get_client

_TTL = 600
_pending: dict[str, dict] = {}


@dataclass
class ConfirmResult:
    ok: bool
    message: str
    detail: dict | None = None


def issue(tool: str, args: dict, principal_name: str) -> str:
    token = uuid.uuid4().hex[:16]
    _pending[token] = {
        "tool": tool,
        "args": args,
        "principal": principal_name,
        "created_at": time.time(),
    }
    return token


def _pop(token: str) -> dict | None:
    item = _pending.pop(token, None)
    if not item:
        return None
    if time.time() - item["created_at"] > _TTL:
        return None
    return item


def _product_id(code: str) -> str | None:
    res = db.execute_readonly(
        "SELECT id FROM wms_products WHERE product_code = %s LIMIT 1" % _q(code)
    )
    return str(res.rows[0]["id"]) if res.rows else None


def _q(s: str) -> str:
    if any(c in s for c in ("'", "\\", ";", "--")):
        raise ValueError("非法参数")
    return f"'{s}'"


def _warehouse_id(code_or_name: str) -> str | None:
    if not code_or_name:
        return None
    v = _q(code_or_name)
    res = db.execute_readonly(
        f"SELECT id FROM wms_warehouses WHERE warehouse_code = {v} OR warehouse_name = {v} LIMIT 1"
    )
    return str(res.rows[0]["id"]) if res.rows else None


def execute(token: str) -> ConfirmResult:
    item = _pop(token)
    if not item:
        return ConfirmResult(ok=False, message="确认令牌无效或已过期，请重新发起。")

    tool, args = item["tool"], item["args"]
    client = get_client()
    try:
        if tool == "register_shortage":
            pid = _product_id(args.get("product_code", ""))
            if not pid:
                return ConfirmResult(ok=False, message=f"找不到 SKU：{args.get('product_code')}")
            payload = {
                "productId": pid,
                "shortageQuantity": int(args.get("quantity") or 0),
                "sourceLocationCode": args.get("location_code") or None,
                "processMethod": "补拣",
                "processRemark": (args.get("reason") or "拣货发现不足")[:120],
                "status": "待处理",
            }
            result = client.add_shortage(payload)
            return ConfirmResult(ok=True, message="缺货登记已写入 WMS", detail={"payload": payload, "id": result.get("id")})

        if tool == "create_replenishment_task":
            pid = _product_id(args.get("product_code", ""))
            if not pid:
                return ConfirmResult(ok=False, message=f"找不到 SKU：{args.get('product_code')}")
            wid = _warehouse_id(args.get("warehouse_code", ""))
            payload = {
                "taskNumber": f"RP{int(time.time())}",
                "taskType": "REPLENISH_TASK",
                "taskStatus": "CREATED",
                "productId": pid,
                "quantity": int(args.get("quantity") or 0),
                "completedQuantity": 0,
                "operator": "AI助手",
                "operationTime": time.strftime("%Y-%m-%d %H:%M:%S"),
                "sourceWarehouseId": wid,
                "targetWarehouseId": wid,
            }
            result = client.add_task(payload)
            return ConfirmResult(ok=True, message="补货任务已写入 WMS", detail={"payload": payload, "id": result.get("id")})

        return ConfirmResult(ok=False, message=f"不支持的写操作：{tool}")
    except (WmsError, ValueError) as e:
        return ConfirmResult(ok=False, message=f"WMS 拒绝执行：{e}")


def pending_count() -> int:
    now = time.time()
    return sum(1 for v in _pending.values() if now - v["created_at"] <= _TTL)
