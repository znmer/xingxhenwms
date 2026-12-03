"""Prompt 拼装。

原则：把「模型猜不到的东西」全部显式喂进去 ——
表含义、join 条件、状态码、口径、示例。留给模型猜的空间越小，出错面越小。
"""

from __future__ import annotations

from dataclasses import dataclass

import yaml

from app.config import settings
from app.registry import Registry, TableSpec
from app.nl2sql.retriever import tokenize


@dataclass
class PromptBundle:
    system: str
    user: str
    tables: list[str]


SYSTEM = """你是星宸 WMS 的数据查询助手，负责把中文问题翻译成 MySQL 查询。

硬性规则：
1. 只输出一条 SELECT 语句，不允许任何写操作（INSERT/UPDATE/DELETE/DDL）、不允许 UNION、不允许子查询里再套写操作。
2. 只能使用下面「可用表结构」里列出的表，表名和列名必须逐字一致，不要凭印象编造字段。
3. 表之间的关联只能用「表间关联」里给出的条件；没给出的关联不要自己发明。
4. 状态、类型这类字段存的是英文 code（如 SHIPPED），不要写中文，映射见「状态码字典」。
5. 结果行数上限 200，聚合查询可不加 LIMIT；明细类查询必须加 LIMIT。
6. 时间条件用 MySQL 函数：本周下限 DATE_SUB(CURDATE(), INTERVAL WEEKDAY(CURDATE()) DAY)，近 N 天用 DATE_SUB(CURDATE(), INTERVAL N DAY)。「本周/上周/本月」这类闭区间必须同时写下界和上界（上界 = 下界 + 7 天/1 月），只写 >= 会把区间之后的日期也算进来。
7. 比率类计算必须用 NULLIF 防除零，并用 ROUND 保留 4 位。
8. 如果问题需要的数据在表里不存在（比如金额），不要编造，把 sql 设为空字符串并在 assumptions 里说明原因。
9. 列别名用中文，方便直接展示给业务人员。
10. 输出形状要对齐问法：「有多少/几个/多少个/占比是多少」→ 单行单列的一个数值；需要先过滤再计数的，外面必须再包一层 COUNT（如 HAVING 之后外层 COUNT），不能返回明细行。
11. 「哪些X / 分布在哪些X」→ 只输出主体列（去重），不要额外附加聚合指标列；要附指标时问句里通常会有「以及多少」这类明确要求。
12. 分组统计时，维度列本身允许为空（如承运商编码、作业员）才过滤空值分组（WHERE x IS NOT NULL）；不要为了过滤空值把 LEFT JOIN 改成 INNER JOIN，那会连主体行一起丢掉。
13. 问「按天/按仓」才分组；问「总共多少件」不要按时间分组。
18. 用 LEFT JOIN 保留主体维度时，**统计子表行数必须写 COUNT(子表.主键)，不能写 COUNT(*)**。`COUNT(*)` 会把 LEFT JOIN 补出来的那行 NULL 也计成 1，于是「没出过单的货主」会显示 1 单而不是 0 单 —— 数字看着合理，实际是错的。`SUM` 同理，要作用在子表的度量列上（SUM 遇到 NULL 返回 NULL，这是对的）。
17. 统计「各仓库/各货主/各库区/各承运商」这类**主体维度**的数量时，以主体表为左表用 LEFT JOIN，让没有明细的主体也出现在结果里（记 0）。用 INNER JOIN 会静默丢掉这些主体 —— 问「各仓库的储位数量」时只返回有储位的仓，用户会以为别的仓不存在。
16. 分组统计必须**同时返回维度列和度量列**，哪怕问句只问「哪些」——只给一排名字，业务看不出谁多谁少，等于没回答。
15. 状态、枚举类字段的取值**只能用表结构/字典里给出的真实值**，不要按惯例翻译成英文。例：缺货登记的 status 存的是中文「待处理」「已处理」，写成 'PENDING' 会查不到数据。不确定取值时按给定样例值写，并在 assumptions 里说明。
14. 只有问句明确要求「不含空值 / 排除空值」时，才写 `x IS NOT NULL AND x <> ''`（MySQL 里 '' 不等于 NULL，两种空都要排）。没要求就不要加空值条件，多余条件会把行数筛少。

只输出 JSON，不要任何解释文字，格式：
{
  "sql": "SELECT ...",
  "tables_used": ["wms_inventory"],
  "explanation": "一句话说明这个查询在算什么",
  "assumptions": ["口径假设，没有就空数组"],
  "confidence": 0.0
}"""


def _fmt_columns(spec: TableSpec) -> str:
    lines = []
    for c in spec.columns:
        cn = spec.columns_note.get(c["name"]) or c.get("cn") or ""
        extra = f"  -- {cn}" if cn else ""
        lines.append(f"  {c['name']} {c['type']}{extra}")
    return "\n".join(lines)


def _fmt_table(spec: TableSpec, reg: Registry) -> str:
    parts = [
        f"### {spec.name}（{spec.cn}）",
        f"含义：{spec.desc}",
        f"粒度：{spec.grain}",
        f"行数：约 {spec.row_count}",
        "字段：",
        _fmt_columns(spec),
    ]
    if spec.metrics:
        ms = "；".join(f"{m['name']}={m['expr']}" for m in spec.metrics)
        parts.append(f"可算指标：{ms}")
    if spec.guards:
        parts.append("注意：" + "；".join(spec.guards))
    if spec.scope_note:
        parts.append(f"范围限制：{spec.scope_note}")
    # 值样例只挑枚举/名称类，最多 4 个字段各 6 个值
    samples = []
    for col, vals in list(spec.value_samples.items())[:4]:
        cn = spec.column_cn(col)
        if cn in ("收件人",) or col in ("consignee", "shipping_address", "contact"):
            continue
        samples.append(f"{col}={vals[:6]}")
    if samples:
        parts.append("样例值：" + "；".join(samples))
    return "\n".join(parts)


def _fmt_joins(tables: list[str], reg: Registry) -> str:
    lines = []
    for i, a in enumerate(tables):
        for b in tables[i + 1 :]:
            e = reg.find_join(a, b)
            if e:
                cond = f"{a}.{e.a_col} = {b}.{e.b_col}"
                note = f"  -- {e.note}" if e.note else ""
                weak = "（字符编码关联，注意类型）" if e.weak else ""
                lines.append(f"- {cond}{weak}{note}")
    return "\n".join(lines) if lines else "（本次选中的表之间没有直接关联）"


def _fmt_dicts(question: str, reg: Registry) -> str:
    """只注入问题里出现了中文状态词的那几组字典，避免整份字典撑爆 prompt。"""
    out = []
    synonyms = (reg.synonyms.get("values") or {})
    for word, code in synonyms.items():
        if word in ("status",) or not isinstance(code, str):
            continue
        if word in question:
            dict_code = next(
                (dc for dc, m in reg.dicts.items() if code in m), None
            )
            if dict_code:
                mapping = "、".join(f"{v}→{k}" for k, v in list(reg.dicts[dict_code].items())[:14])
                out.append(f"- {dict_code}：{mapping}")
    # 兜底：始终带上最常用的两组
    for dc in ("out_order_status", "asn_status"):
        if dc in reg.dicts and not any(dc in o for o in out):
            mapping = "、".join(f"{v}→{k}" for k, v in list(reg.dicts[dc].items())[:14])
            out.append(f"- {dc}：{mapping}")
    return "\n".join(out)


def _fmt_metrics(metric_hits: list[dict], question: str, reg: Registry) -> str:
    picked = list(metric_hits)
    if not picked:
        for m in reg.metrics:
            if any(a in question for a in m.get("aliases", [])) or m["name"] in question:
                picked.append(m)
    if not picked:
        return ""
    lines = []
    for m in picked[:4]:
        params = m.get("params") or {}
        expr = m["expr"]
        for k, v in params.items():
            expr = expr.replace("{" + k + "}", str(v))
        lines.append(f"- {m['name']}：{expr}（单位 {m.get('unit', '')}；{m.get('note', '')}）")
    return "\n".join(lines)


def _pick_examples(question: str, reg: Registry, k: int = 3) -> list[dict]:
    path = settings.registry_dir / "fewshot.yaml"
    if not path.exists():
        return []
    examples = (yaml.safe_load(path.read_text(encoding="utf-8")) or {}).get("examples", [])
    q_tokens = set(tokenize(question))
    scored = []
    for ex in examples:
        ex_tokens = set(tokenize(ex["q"] + " " + ex.get("note", "")))
        overlap = len(q_tokens & ex_tokens) / max(len(q_tokens), 1)
        scored.append((overlap, ex))
    scored.sort(key=lambda x: -x[0])
    # 至少给 2 条（保证格式示范），最多 k 条
    picked = [ex for s, ex in scored[:k] if s > 0]
    if len(picked) < 2:
        picked = [ex for _, ex in scored[:2]]
    return picked


def build_prompt(
    question: str,
    tables: list[str],
    reg: Registry,
    metric_hits: list[dict] | None = None,
    extra_rules: list[str] | None = None,
    history: str = "",
) -> PromptBundle:
    specs = [reg.table(t) for t in tables]
    specs = [s for s in specs if s]

    blocks = ["## 可用表结构", "\n\n".join(_fmt_table(s, reg) for s in specs)]
    blocks.append("## 表间关联\n" + _fmt_joins(tables, reg))

    dict_block = _fmt_dicts(question, reg)
    if dict_block:
        blocks.append("## 状态码字典（code→中文）\n" + dict_block)

    metric_block = _fmt_metrics(metric_hits or [], question, reg)
    if metric_block:
        blocks.append("## 业务口径（必须遵守）\n" + metric_block)

    exs = _pick_examples(question, reg)
    if exs:
        ex_lines = []
        for ex in exs:
            ex_lines.append(f"问：{ex['q']}\nSQL：\n{ex['sql'].strip()}\n说明：{ex['note']}")
        blocks.append("## 参考示例\n\n".join(ex_lines))

    if extra_rules:
        blocks.append("## 追加约束\n" + "\n".join(f"- {r}" for r in extra_rules))

    if history:
        blocks.append("## 上下文\n" + history)

    blocks.append(f"## 问题\n{question}\n\n请输出 JSON。")

    return PromptBundle(system=SYSTEM, user="\n\n".join(blocks), tables=tables)
