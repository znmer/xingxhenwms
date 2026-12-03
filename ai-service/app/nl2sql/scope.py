"""权限注入（三道防线里的第三道：数据范围）。

关键设计：注入发生在 AST 之后，不是在 prompt 里"请求模型注意权限"。
即使模型自己写了 `owner_id = '别人的'`，我们注入的条件会与它 AND 在一起，条件不能互相覆盖。

第二个关键设计：跨表归属用 EXISTS 子查询而不是 JOIN。
   - 加 JOIN 会在 1:N 关系上放大行数，把 SUM/COUNT 算错（这是最隐蔽的错，测试很难发现）
   - EXISTS 只做存在性判断，不改变结果集粒度
"""

from __future__ import annotations

import re
from dataclasses import dataclass, field

import sqlglot
from sqlglot import exp

from app.registry import Registry, TableSpec, get_registry

_SAFE_LITERAL = re.compile(r"^[\w\-\u4e00-\u9fa5.]+$")


@dataclass
class Principal:
    user_id: str
    name: str
    role: str
    owner_ids: list[str] = field(default_factory=list)
    warehouse_ids: list[str] = field(default_factory=list)

    @property
    def owner_unrestricted(self) -> bool:
        return not self.owner_ids

    @property
    def warehouse_unrestricted(self) -> bool:
        return not self.warehouse_ids


@dataclass
class ScopeResult:
    ok: bool
    sql: str = ""
    applied: list[str] = field(default_factory=list)
    blocked: list[str] = field(default_factory=list)
    reason: str = ""


def _lit(v: str) -> str:
    v = str(v)
    if not _SAFE_LITERAL.match(v):
        raise ValueError(f"非法的范围值：{v}")
    return f"'{v}'"


def _in_list(col_expr: str, values: list[str]) -> str:
    return f"{col_expr} IN ({', '.join(_lit(v) for v in values)})"


def _condition_for(
    spec: TableSpec, dim: str, alias: str, values: list[str]
) -> tuple[str | None, str | None]:
    """返回 (条件 SQL, 拒绝原因)。"""
    rule = spec.scope.get(dim)
    if rule is None or rule.kind in ("global",):
        return None, None
    if rule.kind == "deny":
        return None, f"{spec.name} 无法判定{dim}归属，已拒绝查询"
    if rule.kind == "direct":
        return _in_list(f"{alias}.{rule.column}", values), None
    if rule.kind == "direct_or":
        parts = [f"{alias}.{c} IN ({', '.join(_lit(v) for v in values)})" for c in rule.columns]
        return "(" + " OR ".join(parts) + ")", None
    if rule.kind == "self":
        return _in_list(f"{alias}.{rule.column}", values), None
    if rule.kind == "exists":
        on = rule.on.format(alias=alias)
        return (
            f"EXISTS (SELECT 1 FROM {rule.table} ps WHERE {on} "
            f"AND ps.{rule.column} IN ({', '.join(_lit(v) for v in values)}))",
            None,
        )
    if rule.kind == "sql":
        exprs = []
        for v in values:
            exprs.append("(" + rule.expr.format(alias=alias).replace(":scope_value", _lit(v)) + ")")
        return "(" + " OR ".join(exprs) + ")", None
    return None, f"{spec.name} 的{dim}范围规则未知（{rule.kind}）"


def _select_sources(select: exp.Select) -> list[tuple[str, str]]:
    """取该 Select 自身的直接表来源（不进子查询），返回 [(真实表名, 别名)]。

    不用 args["from"]：sqlglot 不同版本里这个键叫 `from` 或 `from_`，
    直接按父链判断「这张表是不是属于当前 Select」更稳，也不会漏掉 JOIN。
    """
    out: list[tuple[str, str]] = []
    for node in select.find_all(exp.Table):
        p = node.parent
        owned = True
        while p is not None and p is not select:
            if isinstance(p, exp.Select):
                owned = False  # 表属于更内层的子查询
                break
            p = p.parent
        if owned:
            out.append((node.name, node.alias or node.name))
    return out


def inject(sql: str, principal: Principal, registry: Registry | None = None) -> ScopeResult:
    reg = registry or get_registry()
    if principal.owner_unrestricted and principal.warehouse_unrestricted:
        return ScopeResult(ok=True, sql=sql, applied=["no_scope_restriction"])

    try:
        tree = sqlglot.parse_one(sql, dialect="mysql")
    except Exception as e:
        return ScopeResult(ok=False, blocked=[], reason=f"AST 解析失败：{e}")

    applied: list[str] = []
    blocked: list[str] = []

    selects = [n for n in tree.walk() if isinstance(n, exp.Select)]
    for sel in selects:
        conds: list[str] = []
        for table_name, alias in _select_sources(sel):
            spec = reg.table(table_name)
            if not spec:
                continue
            if not principal.warehouse_unrestricted:
                cond, err = _condition_for(spec, "warehouse", alias, principal.warehouse_ids)
                if err:
                    blocked.append(err)
                elif cond:
                    conds.append(cond)
                    applied.append(f"{table_name}.warehouse ∈ [{len(principal.warehouse_ids)} 个]")
            if not principal.owner_unrestricted:
                cond, err = _condition_for(spec, "owner", alias, principal.owner_ids)
                if err:
                    blocked.append(err)
                elif cond:
                    conds.append(cond)
                    applied.append(f"{table_name}.owner ∈ [{len(principal.owner_ids)} 个]")

        if conds:
            combined = " AND ".join(f"({c})" for c in conds)
            existing = sel.args.get("where")
            if existing:
                new_cond = exp.condition(f"({existing.this.sql(dialect='mysql')}) AND ({combined})")
                sel.set("where", exp.Where(this=new_cond))
            else:
                sel.set("where", exp.Where(this=exp.condition(combined)))

    if blocked:
        return ScopeResult(ok=False, blocked=blocked, reason="；".join(blocked))

    return ScopeResult(ok=True, sql=tree.sql(dialect="mysql"), applied=applied)
