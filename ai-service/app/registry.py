"""语义层加载器：把 registry/*.yaml 与 auto_schema.json 合成一个可查询的注册表。

设计取舍：
- 语义（表含义、粒度、scope、口径）来自人工 YAML，是权威来源；
- 物理结构（列类型、列注释、值样例）来自 auto_schema.json，自动刷新；
- 两者按表名合并，合并逻辑只在这里实现一次，其他模块不直接读文件。
"""

from __future__ import annotations

import json
from dataclasses import dataclass, field
from functools import lru_cache
from typing import Any

import yaml

from app.config import settings


@dataclass
class ScopeRule:
    kind: str  # direct / direct_or / exists / self / sql / global / deny
    column: str | None = None
    columns: list[str] = field(default_factory=list)
    table: str | None = None
    on: str | None = None
    expr: str | None = None


@dataclass
class TableSpec:
    name: str
    cn: str
    domain: str
    desc: str
    grain: str
    pk: str
    time: str
    scope: dict[str, ScopeRule]
    scope_note: str = ""
    columns_note: dict[str, str] = field(default_factory=dict)
    metrics: list[dict[str, Any]] = field(default_factory=list)
    guards: list[str] = field(default_factory=list)
    aliases: list[str] = field(default_factory=list)
    sample_q: list[str] = field(default_factory=list)
    # 来自 auto_schema
    columns: list[dict[str, Any]] = field(default_factory=list)
    row_count: int = 0
    value_samples: dict[str, list] = field(default_factory=dict)

    def column_names(self) -> list[str]:
        return [c["name"] for c in self.columns]

    def column_cn(self, col: str) -> str:
        c = next((c for c in self.columns if c["name"] == col), None)
        if not c:
            return ""
        return self.columns_note.get(col) or c.get("cn") or ""

    def time_columns(self) -> list[str]:
        return [
            c["name"]
            for c in self.columns
            if c["data_type"] in ("datetime", "timestamp", "date")
        ]


@dataclass
class JoinEdge:
    a: str
    a_col: str
    b: str
    b_col: str
    card: str = "many_to_one"
    weak: bool = False
    note: str = ""


class Registry:
    def __init__(self) -> None:
        base = settings.registry_dir
        tables_raw = _load_yaml(base / "tables.yaml")["tables"]
        joins_raw = (_load_yaml(base / "joins.yaml") or {}).get("joins", [])
        metrics_raw = (_load_yaml(base / "metrics.yaml") or {}).get("metrics", [])
        syn_raw = _load_yaml(base / "synonyms.yaml") or {}
        dicts_raw = (_load_yaml(base / "dicts.yaml") or {}).get("dicts", {})
        auto = json.loads((base / "auto_schema.json").read_text(encoding="utf-8"))

        self.tables: dict[str, TableSpec] = {}
        for t in tables_raw:
            scope = {}
            for key, rule in (t.get("scope") or {}).items():
                scope[key] = ScopeRule(
                    kind=rule.get("kind", "global"),
                    column=rule.get("column"),
                    columns=rule.get("columns") or [],
                    table=rule.get("table"),
                    on=rule.get("on_sql"),
                    expr=rule.get("expr"),
                )
            spec = TableSpec(
                name=t["name"],
                cn=t["cn"],
                domain=t.get("domain", ""),
                desc=t.get("desc", ""),
                grain=t.get("grain", ""),
                pk=t.get("pk", "id"),
                time=t.get("time", "create_time"),
                scope=scope,
                scope_note=t.get("scope_note", ""),
                columns_note=t.get("columns_note") or {},
                metrics=t.get("metrics") or [],
                guards=t.get("guards") or [],
                aliases=t.get("aliases") or [],
                sample_q=t.get("sample_q") or [],
            )
            phys = auto["tables"].get(t["name"])
            if phys:
                spec.columns = phys["columns"]
                spec.row_count = phys.get("row_count", 0)
                spec.value_samples = phys.get("value_samples", {})
            self.tables[spec.name] = spec

        self.joins: list[JoinEdge] = [JoinEdge(**j) for j in joins_raw]
        self.metrics: list[dict[str, Any]] = metrics_raw
        self.synonyms: dict[str, Any] = syn_raw
        self.dicts: dict[str, dict[str, str]] = dicts_raw
        self.unsupported: list[dict[str, Any]] = syn_raw.get("unsupported", [])
        # 反向索引：表名 → 边
        self._edges: dict[str, list[JoinEdge]] = {}
        for e in self.joins:
            self._edges.setdefault(e.a, []).append(e)
            self._edges.setdefault(e.b, []).append(e)

    # ---------------- 查询 ----------------
    def table(self, name: str) -> TableSpec | None:
        return self.tables.get(name)

    def edges_of(self, name: str) -> list[JoinEdge]:
        return self._edges.get(name, [])

    def neighbors(self, name: str) -> set[str]:
        return {e.b if e.a == name else e.a for e in self.edges_of(name)}

    def bridge_tables(self, selected: list[str], question: str = "", max_add: int = 3) -> list[str]:
        """把选中表之间缺失的桥表补进来（只补 1 跳，避免把 prompt 撑爆）。

        两类桥表值得补：
          1. 问句里点名的维度表 —— 问「各货主」就必须带 wms_cargo_owners，否则模型只能给出 owner_id；
          2. 带有 owner/warehouse/product 关键字段的表 —— 权限注入与 join 都需要它。
        """
        have = set(selected)
        q = question or ""
        mentioned: list[str] = []
        rest: list[str] = []
        for t in selected:
            for nb in self.neighbors(t):
                if nb in have:
                    continue
                spec = self.table(nb)
                if not spec:
                    continue
                names = [spec.cn] + list(spec.aliases)
                if q and any(n and n in q for n in names):
                    if nb not in mentioned:
                        mentioned.append(nb)
                elif {"owner_id", "warehouse_id", "product_id", "sku_id"} & set(spec.column_names()):
                    if nb not in rest:
                        rest.append(nb)
        out = []
        for a in mentioned + rest:
            if a not in out and a not in have:
                out.append(a)
        return out[:max_add]

    def join_condition(self, e: JoinEdge, left_alias: str, right_alias: str) -> str:
        if e.card == "many_to_one":
            return f"{left_alias}.{e.a_col} = {right_alias}.{e.b_col}"
        return f"{left_alias}.{e.a_col} = {right_alias}.{e.b_col}"

    def has_join_edge(self, a: str, b: str) -> bool:
        return any(
            (e.a == a and e.b == b) or (e.a == b and e.b == a) for e in self.joins
        )

    def find_join(self, a: str, b: str) -> JoinEdge | None:
        return next(
            (e for e in self.joins if (e.a == a and e.b == b) or (e.a == b and e.b == a)),
            None,
        )

    def dict_of(self, code: str) -> dict[str, str]:
        return self.dicts.get(code, {})

    def value_to_code(self, word: str) -> tuple[str, str] | None:
        """中文状态词 → (dict_code, code)。用于把「已发货」翻成 SHIPPED。"""
        for code, mapping in self.dicts.items():
            for k, v in mapping.items():
                if v == word:
                    return code, k
        return None

    def all_value_index(self) -> dict[str, list[str]]:
        """值 → 出现的表，用于「问句里出现具体仓库名/货主名」时定位表。"""
        idx: dict[str, list[str]] = {}
        for spec in self.tables.values():
            for col, vals in spec.value_samples.items():
                for v in vals:
                    s = str(v)
                    if len(s) < 2:
                        continue
                    idx.setdefault(s, [])
                    if spec.name not in idx[s]:
                        idx[s].append(spec.name)
        return idx


def _load_yaml(path):
    if not path.exists():
        return None
    return yaml.safe_load(path.read_text(encoding="utf-8"))


@lru_cache(maxsize=1)
def get_registry() -> Registry:
    return Registry()
