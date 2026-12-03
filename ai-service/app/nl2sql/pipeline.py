"""NL2SQL 主链路。

    guard → 检索 Top-5 → 拼 prompt → 生成 → AST 校验 → 权限注入 → 执行 →（失败则自修复）→ 降级 → 组答

每一步都写 trace。顺序上有一个刻意的安排：
**校验在注入之前**。先保证 SQL 结构合法（不含写操作、只碰白名单表），
再加权限条件；如果反过来，注入后的 SQL 可能带进新结构，校验就白做了。
"""

from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any

from app import db, scope_check, trace as trace_mod
from app.config import settings
from app.llm import parse_json_block, sql_llm
from app.nl2sql import answer as answer_mod
from app.nl2sql import guard, templates
from app.nl2sql.prompt import build_prompt
from app.nl2sql.retriever import get_retriever
from app.nl2sql.scope import Principal, inject
from app.nl2sql.validator import validate
from app.registry import get_registry


@dataclass
class QueryAnswer:
    answer: str = ""
    sql: str = ""
    table: dict[str, Any] = field(default_factory=dict)
    tables_used: list[str] = field(default_factory=list)
    metric_notes: list[str] = field(default_factory=list)
    assumptions: list[str] = field(default_factory=list)
    degraded: bool = False
    degrade_reason: str = ""
    refusal: bool = False
    reason: str = ""
    suggest: str = ""
    warnings: list[str] = field(default_factory=list)
    scope_applied: list[str] = field(default_factory=list)
    latency: dict[str, int] = field(default_factory=dict)
    trace_id: str = ""
    candidates: list[dict] = field(default_factory=list)

    def to_dict(self) -> dict:
        return self.__dict__ | {"table": self.table}


def _metric_notes(metric_hits: list[dict]) -> list[str]:
    return [f"{m['name']}：{m.get('note', '')}" for m in metric_hits[:2]]


def run(
    question: str,
    principal: Principal | None = None,
    use_llm: bool = True,
    top_k: int = 5,
    on_step=None,
) -> QueryAnswer:
    reg = get_registry()
    principal = principal or Principal(user_id="system", name="系统", role="admin")
    tr = trace_mod.new(question, kind="query", principal=principal.name)
    tr._on_step = on_step
    out = QueryAnswer(trace_id=tr.id)

    # ---------- 1. 守卫 ----------
    with tr.step("guard") as s:
        g = guard.check(question, reg)
        s.detail = {"blocked": g.blocked, "matched": g.matched, "topic": g.topic}
    if g.blocked:
        out.refusal = True
        out.answer = g.reason + (f"\n\n可以试试：{g.suggest}" if g.suggest else "")
        out.reason = g.reason
        out.suggest = g.suggest
        tr.answer, tr.blocked_reason = out.answer, g.reason
        trace_mod.save(tr)
        out.latency = {"total": tr.total_ms}
        return out

    # ---------- 2. 检索 ----------
    with tr.step("retrieve") as s:
        rr = get_retriever().retrieve(question)
        s.detail = rr.debug()
    out.candidates = rr.debug()["scores"][:5]
    out.metric_notes = _metric_notes(rr.metric_hits)

    # ---------- 2.5 范围越权前置识别 ----------
    with tr.step("scope_precheck") as s:
        violation = scope_check.detect(question, principal)
        s.detail = {"violation": violation.__dict__ if violation else None}
    if violation:
        dim = "货主" if violation.dim == "owner" else "仓库"
        allowed = "、".join(violation.allowed[:5]) or "（无）"
        out.refusal = True
        out.reason = f"你没有「{violation.name}」这个{dim}的数据权限"
        out.answer = (
            f"你当前只能查看{dim}：{allowed}。"
            f"「{violation.name}」不在你的权限范围内，所以这个查询我没法执行。"
        )
        tr.answer, tr.blocked_reason = out.answer, out.reason
        trace_mod.save(tr)
        out.latency = {"total": tr.total_ms}
        return out


    # ---------- 3. 生成 + 校验 + 注入 + 执行（含自修复）----------
    prev_sql, feedback = "", ""
    exec_result = None
    final_sql = ""
    explanation = ""
    assumptions: list[str] = []

    for attempt in range(settings.max_repair + 1):
        with tr.step(f"generate#{attempt + 1}") as s:
            bundle = build_prompt(
                question,
                rr.tables,
                reg,
                metric_hits=rr.metric_hits,
                history=(
                    f"上一版 SQL（未通过）：\n{prev_sql}\n失败原因：{feedback}\n请修正后重新输出。"
                    if prev_sql
                    else ""
                ),
            )
            s.detail = {"tables": rr.tables, "prompt_chars": len(bundle.user)}
            try:
                llm_res = sql_llm().complete(
                    bundle.system, bundle.user, temperature=0.0, json_mode=True
                )
                parsed = parse_json_block(llm_res.text)
                sql = (parsed.get("sql") or "").strip()
                explanation = parsed.get("explanation") or ""
                assumptions = parsed.get("assumptions") or []
                s.detail["latency_ms"] = llm_res.latency_ms
                s.detail["usage"] = llm_res.usage
            except Exception as e:
                s.ok = False
                s.error = str(e)
                feedback = f"生成失败：{e}"
                continue

        if not sql:
            # 模型自己判断答不了（比如问金额）
            reason = "；".join(assumptions) or "该问题需要的数据在系统中不存在。"
            out.refusal = True
            out.answer = reason
            out.reason = reason
            tr.answer, tr.blocked_reason = out.answer, reason
            trace_mod.save(tr)
            out.latency = {"total": tr.total_ms}
            return out

        with tr.step(f"validate#{attempt + 1}") as s:
            v = validate(sql, reg)
            s.detail = {
                "ok": v.ok,
                "errors": v.errors,
                "warnings": v.warnings,
                "tables": v.tables,
                "repaired": v.repaired_note,
            }
        if not v.ok:
            prev_sql, feedback = sql, "；".join(v.errors)
            out.warnings.extend(v.warnings)
            continue

        with tr.step(f"scope#{attempt + 1}") as s:
            sc = inject(v.sql, principal, reg)
            s.detail = {"ok": sc.ok, "applied": sc.applied, "blocked": sc.blocked}
        if not sc.ok:
            # 权限问题不重试：不是模型能修的
            out.refusal = True
            out.answer = f"这个查询超出了你的数据权限范围：{sc.reason}"
            out.reason = sc.reason
            tr.answer, tr.blocked_reason = out.answer, sc.reason
            trace_mod.save(tr)
            out.latency = {"total": tr.total_ms}
            return out
        out.scope_applied = sc.applied
        out.warnings.extend(v.warnings)
        final_sql = sc.sql

        with tr.step(f"execute#{attempt + 1}") as s:
            try:
                exec_result = db.execute_readonly(final_sql)
                s.detail = {
                    "rows": exec_result.row_count,
                    "ms": exec_result.elapsed_ms,
                    "truncated": exec_result.truncated,
                }
            except Exception as e:
                s.ok = False
                s.error = str(e)
                prev_sql = final_sql
                feedback = f"执行报错：{e}"
                exec_result = None
                continue
        break

    # ---------- 4. 降级 ----------
    if exec_result is None:
        tpl = templates.build(question)
        if not tpl:
            out.refusal = True
            out.answer = "没能为这个问题生成可执行的查询，也没找到合适的模板。可以换个说法，或说得更具体一些（比如时间范围、仓库名）。"
            out.reason = feedback
            tr.answer = out.answer
            trace_mod.save(tr)
            out.latency = {"total": tr.total_ms}
            return out

        tpl_sql, tpl_meta = tpl
        with tr.step("degrade") as s:
            v2 = validate(tpl_sql, reg)
            sc2 = inject(v2.sql, principal, reg) if v2.ok else None
            if not v2.ok or not sc2 or not sc2.ok:
                s.ok = False
                s.error = "；".join(v2.errors) + ("" if not sc2 else "；".join(sc2.blocked))
                out.refusal = True
                out.answer = "查询生成失败，降级模板也不可用。"
                tr.answer = out.answer
                trace_mod.save(tr)
                out.latency = {"total": tr.total_ms}
                return out
            final_sql = sc2.sql
            out.scope_applied = sc2.applied
            try:
                exec_result = db.execute_readonly(final_sql)
                s.detail = {"rows": exec_result.row_count, "template": tpl_meta.key}
            except Exception as e:
                s.ok = False
                s.error = str(e)
                out.refusal = True
                out.answer = f"查询与降级模板都执行失败：{e}"
                tr.answer = out.answer
                trace_mod.save(tr)
                out.latency = {"total": tr.total_ms}
                return out

        out.degraded = True
        out.degrade_reason = feedback or "生成结果不可用"
        out.metric_notes = [tpl_meta.note] if tpl_meta.note else []
        explanation = f"已降级为模板查询「{tpl_meta.name}」，回答的是同类问题的通用口径，可能不完全对应你的原问题。"

    # ---------- 5. 组答 ----------
    with tr.step("answer") as s:
        ans = answer_mod.synthesize(
            question,
            exec_result,
            explanation=explanation if not out.degraded else "",
            metric_notes=out.metric_notes,
            use_llm=use_llm,
        )
        s.detail = {"numbers_ok": ans.numbers_ok, "dropped": ans.dropped_sentences}
    text = ans.text
    if out.degraded:
        text = f"（{explanation}）{text}"

    out.answer = text
    out.sql = final_sql
    out.table = exec_result.to_table(limit=50)
    out.tables_used = list(reg_table_names(final_sql, reg))
    out.assumptions = [a for a in assumptions if a]
    out.latency = {
        "total": tr.total_ms,
        **{st.name.split("#")[0]: st.latency_ms for st in tr.steps},
    }
    tr.answer, tr.sql, tr.degraded = text, final_sql, out.degraded
    trace_mod.save(tr)
    return out


def reg_table_names(sql: str, reg) -> list[str]:
    """从最终 SQL 里反查用到的表，用于前端展示与回归统计。"""
    import sqlglot
    from sqlglot import exp

    try:
        tree = sqlglot.parse_one(sql, dialect="mysql")
        names = []
        for t in tree.find_all(exp.Table):
            if t.name in reg.tables and t.name not in names:
                names.append(t.name)
        return names
    except Exception:
        return []
