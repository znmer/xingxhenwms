"""SQL AST 校验（三道防线里的第二道）。

只读账号是"硬"防线，这一层是"准"防线：它保证模型生成的东西在语义上也是安全的 ——
不会去碰系统表、不会笛卡尔积、不会引用不存在的字段、不会漏掉 LIMIT。

为什么在 AST 上做而不是正则：正则挡不住 `/*x*/DELETE`、挡不住 schema 限定名、
也判断不了"这个 join 是不是合法的"。AST 能拿到结构化事实。
"""

from __future__ import annotations

import re
from dataclasses import dataclass, field

import sqlglot
from sqlglot import exp

from app.config import settings
from app.registry import Registry, get_registry

# 明确禁止的节点类型（写操作 / DDL / 运维命令）
FORBIDDEN_NODES = (
    exp.Insert,
    exp.Update,
    exp.Delete,
    exp.Create,
    exp.Drop,
    exp.Alter,
    exp.Merge,
    exp.Command,
    exp.TruncateTable if hasattr(exp, "TruncateTable") else exp.Command,
)

FORBIDDEN_FUNCS = {
    "sleep",
    "benchmark",
    "load_file",
    "get_lock",
    "release_lock",
    "updatexml",
    "extractvalue",
    "sys_eval",
    "sys_exec",
    "into_outfile",
    "into_dumpfile",
}

FORBIDDEN_SCHEMAS = {"information_schema", "performance_schema", "mysql", "sys"}

SYS_TABLE_PREFIX = ("sys_", "qrtz_", "jimu_", "onl_", "airag_")


@dataclass
class ValidationResult:
    ok: bool
    sql: str = ""
    errors: list[str] = field(default_factory=list)
    warnings: list[str] = field(default_factory=list)
    tables: list[str] = field(default_factory=list)
    repaired_note: list[str] = field(default_factory=list)

    def fail(self, msg: str) -> "ValidationResult":
        self.ok = False
        self.errors.append(msg)
        return self


def _table_aliases(tree: exp.Expression) -> dict[str, str]:
    """alias -> 真实表名（alias 缺省时用表名本身）。"""
    out: dict[str, str] = {}
    for t in tree.find_all(exp.Table):
        name = t.name
        alias = t.alias or name
        out[alias] = name
    return out


def _is_aggregate(tree: exp.Expression) -> bool:
    if tree.find(exp.Group):
        return True
    return any(True for _ in tree.find_all(exp.AggFunc))


def validate(sql: str, registry: Registry | None = None, max_rows: int | None = None) -> ValidationResult:
    reg = registry or get_registry()
    limit = max_rows or settings.max_rows
    res = ValidationResult(ok=True)

    raw = (sql or "").strip().rstrip(";")
    if not raw:
        return res.fail("SQL 为空")

    # 先做廉价的字符串级拦截，能挡住明显恶意与 OUTFILE 之类
    low = raw.lower()
    if "into outfile" in low or "into dumpfile" in low:
        return res.fail("禁止导出文件（INTO OUTFILE/DUMPFILE）")
    if re.search(r"\b(insert|update|delete|drop|truncate|alter|create|grant|revoke)\b", low):
        return res.fail("检测到写操作关键字，只允许 SELECT")

    try:
        statements = [s for s in sqlglot.parse(raw, dialect="mysql") if s is not None]
    except Exception as e:
        return res.fail(f"SQL 解析失败：{e}")

    if len(statements) != 1:
        return res.fail(f"只允许单条语句，实际 {len(statements)} 条")
    tree = statements[0]

    # 根节点必须是 SELECT
    if isinstance(tree, (exp.Union, exp.Intersect, exp.Except)):
        return res.fail("不允许 UNION / INTERSECT / EXCEPT（会绕过权限注入）")
    if not isinstance(tree, exp.Select):
        return res.fail(f"只允许 SELECT 查询，实际是 {type(tree).__name__}")
    if tree.find(exp.Union) or tree.find(exp.Intersect) or tree.find(exp.Except):
        return res.fail("不允许 UNION / INTERSECT / EXCEPT（会绕过权限注入）")

    for node in tree.walk():
        if isinstance(node, FORBIDDEN_NODES):
            return res.fail(f"禁止的语句类型：{type(node).__name__}")

    # 表白名单 + schema 检查
    tables: list[str] = []
    for t in tree.find_all(exp.Table):
        name = t.name
        db = t.db or ""
        if db and db.lower() in FORBIDDEN_SCHEMAS:
            return res.fail(f"禁止访问系统库：{db}")
        if db and db != settings.mysql_db:
            return res.fail(f"禁止访问其他库：{db}")
        if name.startswith(SYS_TABLE_PREFIX):
            return res.fail(f"禁止访问系统表：{name}")
        if name not in reg.tables:
            return res.fail(f"表 {name} 不在可查询范围内（仅限 32 张 wms 业务表）")
        if name not in tables:
            tables.append(name)
    res.tables = tables

    # 函数白名单（黑名单式：拦危险的）
    for f in tree.find_all(exp.Func):
        fname = (f.sql_name() or "").lower()
        if fname in FORBIDDEN_FUNCS:
            return res.fail(f"禁止调用函数：{fname}")

    # JOIN 质量：必须有 ON，且不能在关系图里不存在
    alias_map = _table_aliases(tree)
    for join in tree.find_all(exp.Join):
        on = join.args.get("on")
        kind = (join.args.get("kind") or "").upper()
        if kind == "CROSS":
            return res.fail("禁止 CROSS JOIN 或缺 ON 条件（会产生笛卡尔积）")
        if on is None:
            return res.fail("JOIN 缺少 ON 条件（疑似笛卡尔积）")
        if isinstance(on, exp.Boolean) or "1 = 1" in on.sql():
            return res.fail("JOIN 条件恒为真（疑似笛卡尔积）")
        jt = join.this
        if isinstance(jt, exp.Table):
            right = jt.name
            # 找这条 JOIN 之前的左表（用第一个 FROM 表做代表）
            left = next(iter(p.name for p in tree.find_all(exp.Table) if p is not jt), None)
            if left and right and not reg.has_join_edge(left, right):
                # 只在两者都是登记表时判定，桥接表可能通过中间表join
                via = set(reg.neighbors(left)) & set(reg.neighbors(right))
                if not via:
                    res.warnings.append(f"JOIN {left} ↔ {right} 不在关系图中，已记录风险")

    # 列存在性：能确定归属的列必须真实存在（拦住模型编字段）
    col_errors = []
    for col in tree.find_all(exp.Column):
        qualifier = col.table
        col_name = col.name
        if not qualifier:
            continue
        table = alias_map.get(qualifier)
        if not table:
            continue
        spec = reg.table(table)
        if spec and col_name not in spec.column_names():
            col_errors.append(f"{table}.{col_name}")
    if col_errors:
        return res.fail("引用了不存在的字段：" + "、".join(sorted(set(col_errors))[:5]))

    # LIMIT：明细查询补默认上限；聚合查询不强制（但保留语句自带 LIMIT）
    if not tree.args.get("limit") and not _is_aggregate(tree):
        tree = tree.limit(limit)
        res.repaired_note.append(f"补充 LIMIT {limit}")

    res.sql = tree.sql(dialect="mysql")
    return res
