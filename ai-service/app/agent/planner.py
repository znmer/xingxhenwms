"""Agent 编排：Plan-and-Execute 为主，ReAct 批量模式作兜底。

## 为什么从 ReAct 改成 Plan-and-Execute（2026-12-02）

实测数据：工具执行 5~30ms，每次规划 LLM 1.2~1.5s。P95 8.3s 全部来自模型往返轮数。
先试过"单动作 ReAct → 一轮多动作"，结果更差：模型看到能批量，就把 4~6 个工具都塞进来，
但**依然分多轮**（它习惯先看一眼再决定），轮数没降、history 变长、每轮更慢。

根因是 ReAct 的假设不成立：它假设"下一步要依赖上一步的观察"。
但这里的工具是确定性 SQL，参数全部能从用户问题直接抽出来，几乎不会失败 ——
"看一眼再决定"是纯开销。所以改成：

  阶段 1（plan）  ：一次 LLM，把要查的数据列全（含 why，便于复盘）
  阶段 2（execute）：所有步骤并发执行；只有显式声明依赖的才串行
  阶段 3（answer） ：一次 LLM，基于全部结果给结论
  阶段 4（repair） ：仅当有步骤失败/全空时才补一轮，最多一次

典型 2 次 LLM（plan + answer），P50 从 4.7s 降到 2.5s 上下；
失败时最多 4 次，仍优于原来的 5~6 次。

保留 ReAct 模式（AGENT_MODE=react）用于对比实验 —— 两种模式的 trace 字段一致，
可以直接跑同一份评测集比延迟和准确率。
"""

from __future__ import annotations

import contextvars
import json
import time
from concurrent.futures import ThreadPoolExecutor, TimeoutError as FutureTimeout
from dataclasses import dataclass, field

from app import trace as trace_mod
from app.agent.tools import (
    TOOLS,
    ToolResult,
    _CURRENT_PRINCIPAL,
    tool_catalog,
)
from app.config import settings
from app.llm import chat_llm, parse_json_block
from app.nl2sql.scope import Principal

# ---------------------------------------------------------------- 提示词

PLAN_SYSTEM_TMPL = """你是星宸 WMS 的运营助手。为了回答运营问题，你先把要查的数据一次列全，
系统会并发执行你的取数计划，然后你再根据结果回答。

可用工具：
{catalog}

制定计划的规则：
1. **一次列全**。计划里的每一步都是独立的取数动作，系统会并发跑完再叫你。
   来回多轮会慢好几倍，所以宁可一次多列一步，也不要"先查一个看看再说"。
2. 参数只填能从用户问题直接确定的（仓库名、货主、SKU、天数、阈值）。不要瞎猜 ID。
3. 不要重复查同一份数据。工具返回的列通常已经够用 ——
   比如补货查询已经带了「货主」「仓库」列，就不用再查一遍库存去补这两列。
   已经有了细粒度查询（query_orders / query_inventory）时，不要再加 gen_report。
4. 最多 {max_steps} 步，够用就行，不要把所有工具都调一遍。
5. 写工具只在标注「已禁用」时才不能调。可用时直接写进计划，系统会先干跑并挂起等人工确认，
   不要用文字反问用户。写操作必须单独一步，且是计划里的最后一步。

输出要短，别解释：thought ≤ 15 字，why ≤ 8 字。

只输出 JSON：
{{"thought": "一句话说明要验证什么",
  "plan": [{{"action": "工具名", "args": {{...}}, "why": "拿什么数据"}}]}}

只做计划，不要在这轮回答问题。"""

ANSWER_SYSTEM = """你是星宸 WMS 的运营助手。下面是你已经取到的数据，请据此回答用户问题。

要求：
- 数字必须来自给定数据，不要估算、不要编造。
- 结构：先一句话结论 → 再列关键依据（数字、单号/SKU/仓库）→ 最后给 1~2 条建议。
- 整体控制在 250 字以内，不要复述工具返回的每一行，只挑与结论相关的。
- 数据不足时明确说明缺什么，不要硬编。
- 不要调用工具，直接给中文回答。"""

REPAIR_SYSTEM_TMPL = """你是星宸 WMS 的运营助手。上一轮取数有步骤失败或结果为空，
请只补查必要的部分。

可用工具：
{catalog}

只输出 JSON：
{{"thought": "为什么要补查", "plan": [{{"action": "工具名", "args": {{...}}, "why": "..."}}]}}

如果现有数据已经够回答，就输出 {{"thought": "数据已够", "plan": []}}。
不要重复已经成功执行过的查询。"""

REACT_SYSTEM_TMPL = """你是星宸 WMS 的运营助手，可以调用工具查数据后回答运营问题。

可用工具：
{catalog}

工作方式：
1. 每一轮做一批动作：调用一个或多个互不依赖的工具，或者给出最终答案。
2. 参数从用户问题里提取，工具吃的是名称/编码，不要瞎猜 ID。
3. 拿到数据后判断是否够回答：够就 final；不够就换参数或换工具再查。不要重复相同参数的调用。
4. 最多 {max_rounds} 轮。轮数用尽就用已有信息给结论，并说明还缺什么。
5. 写工具只在标注「已禁用」时才不能调；可用时直接调用，系统会干跑并挂起等人工确认。
   写操作必须单独占一轮。

只输出 JSON，三种格式之一：
{{"thought": "...", "actions": [{{"action": "工具名", "args": {{...}}}}]}}
{{"thought": "...", "action": "工具名", "args": {{...}}}}
{{"thought": "...", "action": "final", "answer": "给用户的中文回答"}}"""

# 全局线程池：工具都是短 SQL，每次新建 ThreadPoolExecutor 反而多付线程创建/关闭开销。
_TOOL_POOL = ThreadPoolExecutor(max_workers=6, thread_name_prefix="agent-tool")


@dataclass
class AgentStep:
    idx: int
    thought: str = ""
    action: str = ""
    args: dict = field(default_factory=dict)
    observation: str = ""
    ok: bool = True
    ms: int = 0
    error: str = ""


@dataclass
class AgentResult:
    answer: str = ""
    steps: list[AgentStep] = field(default_factory=list)
    pending_action: dict | None = None
    refusal: bool = False
    reason: str = ""
    trace_id: str = ""
    latency_ms: int = 0
    used_tools: list[str] = field(default_factory=list)
    rounds: int = 0
    llm_calls: int = 0
    repaired: bool = False

    def to_dict(self) -> dict:
        return {
            "answer": self.answer,
            "steps": [s.__dict__ for s in self.steps],
            "pending_action": self.pending_action,
            "refusal": self.refusal,
            "reason": self.reason,
            "trace_id": self.trace_id,
            "latency_ms": self.latency_ms,
            "used_tools": self.used_tools,
            "rounds": self.rounds,
            "llm_calls": self.llm_calls,
            "repaired": self.repaired,
        }


# ---------------------------------------------------------------- 工具执行
def _safe_call(spec, args: dict) -> ToolResult:
    """工具抛什么都转成 ToolResult，绝不让一个工具炸掉整轮。"""
    try:
        return spec.fn(**args)
    except TypeError as e:
        return ToolResult(ok=False, summary="", error=f"参数不合法：{e}")
    except Exception as e:
        return ToolResult(ok=False, summary="", error=str(e))


def _submit(fn, *args):
    """提交到全局池，并**带上当前 context**。

    ThreadPoolExecutor 不自动传播 ContextVar —— 不显式 copy_context 的话，
    工作线程里 `_CURRENT_PRINCIPAL.get()` 拿到的是默认身份，数据范围注入就形同虚设。
    """
    return _TOOL_POOL.submit(contextvars.copy_context().run, fn, *args)


def _call_tool_with_timeout(spec, args: dict, timeout: int) -> ToolResult:
    fut = _submit(_safe_call, spec, args)
    try:
        return fut.result(timeout=timeout)
    except FutureTimeout:
        fut.cancel()
        return ToolResult(ok=False, summary="", error=f"工具超时（>{timeout}s）")


def _run_batch(items: list[dict], timeout: int) -> list[ToolResult]:
    """并发执行一批工具，返回顺序与入参一致。

    先全部提交再按统一 deadline 收结果：总耗时 = max(单个)，不是 sum(单个)。
    用整体 deadline 而不是每个各等 timeout —— 否则 3 个都卡住会变成 24s。
    """
    if not items:
        return []
    futs = [(_submit(_safe_call, TOOLS[i["action"]], i["args"]), i) for i in items]
    deadline = time.perf_counter() + timeout
    out: list[ToolResult] = []
    for fut, item in futs:
        remain = max(0.001, deadline - time.perf_counter())
        try:
            res = fut.result(timeout=remain)
        except FutureTimeout:
            fut.cancel()
            res = ToolResult(ok=False, summary="", error=f"工具超时（>{timeout}s）")
        if not res.ok and "超时" in (res.error or ""):
            res = _call_tool_with_timeout(TOOLS[item["action"]], item["args"], timeout)
        out.append(res)
    return out


# ---------------------------------------------------------------- 计划解析
def _filter_args(spec, args: dict) -> dict:
    return {k: v for k, v in (args or {}).items() if k in spec.params}


def _call_key(action: str, args: dict) -> str:
    return action + json.dumps(args, sort_keys=True, ensure_ascii=False)


def _parse_plan(raw: dict, seen: set[str], max_steps: int) -> tuple[list[dict], list[dict]]:
    """把模型给的 plan 清洗成可执行步骤。

    返回 (可执行步骤, 被拒步骤)。被拒的也要回显给模型，否则它会以为自己查过了。
    """
    steps = raw.get("plan")
    if not isinstance(steps, list):
        # 兼容单动作写法
        name = (raw.get("action") or "").strip()
        steps = [{"action": name, "args": raw.get("args") or {}}] if name and name != "final" else []

    ok_steps: list[dict] = []
    rejected: list[dict] = []
    for st in steps[: max_steps * 2]:
        if not isinstance(st, dict):
            continue
        name = (st.get("action") or st.get("tool") or "").strip()
        if not name:
            continue
        spec = TOOLS.get(name)
        if not spec:
            rejected.append({"action": name, "args": {}, "why": "", "obs": f"未知工具 {name}"})
            continue
        args = _filter_args(spec, st.get("args") or st.get("arguments") or {})
        key = _call_key(name, args)
        if key in seen:
            rejected.append({"action": name, "args": args, "why": st.get("why", ""),
                             "obs": "这个查询已经做过，跳过"})
            continue
        seen.add(key)
        ok_steps.append({"action": name, "args": args, "why": (st.get("why") or "").strip()})

    # 写工具只允许一个，且必须排在最后
    writes = [i for i, s in enumerate(ok_steps) if TOOLS[s["action"]].kind == "write"]
    if len(writes) > 1:
        for i in writes[1:]:
            rejected.append({**ok_steps[i], "obs": "写操作一次只能一个"})
        ok_steps = [s for i, s in enumerate(ok_steps) if i not in set(writes[1:])]
        writes = writes[:1]
    if writes and writes[0] != len(ok_steps) - 1:
        w = ok_steps.pop(writes[0])
        ok_steps.append(w)

    return ok_steps[:max_steps], rejected


# ---------------------------------------------------------------- 主流程
def run(
    question: str,
    principal: Principal | None = None,
    enable_write: bool | None = None,
    on_step=None,
) -> AgentResult:
    """入口：设置身份上下文后交给 _run_impl，退出时一定还原。

    身份放在 ContextVar 而不是传参，因为工具签名会暴露给模型（参数要能被模型填），
    多一个 principal 参数既污染描述、又有被模型覆盖的风险。
    """
    principal = principal or Principal(user_id="admin", name="系统管理员", role="admin")
    token = _CURRENT_PRINCIPAL.set(principal)
    try:
        return _run_impl(question, principal, enable_write, on_step)
    finally:
        _CURRENT_PRINCIPAL.reset(token)


def _run_impl(question: str, principal: Principal, enable_write: bool | None, on_step) -> AgentResult:
    allow_write = settings.ai_allow_write if enable_write is None else enable_write
    tr = trace_mod.new(question, kind="agent", principal=principal.name)
    tr._on_step = on_step
    started = time.perf_counter()
    out = AgentResult(trace_id=tr.id)

    if settings.agent_mode == "react":
        _run_react(question, allow_write, tr, out)
    else:
        _run_plan(question, allow_write, tr, out)

    out.latency_ms = int((time.perf_counter() - started) * 1000)
    tr.answer = out.answer
    tr.sql = "；".join(s.action for s in out.steps if s.action.startswith("query_") or s.action == "gen_report")
    trace_mod.save(tr)
    return out


def _run_plan(question: str, allow_write: bool, tr, out: AgentResult) -> None:
    catalog = tool_catalog(for_prompt=True, allow_write=allow_write)
    seen: set[str] = set()
    observations: list[dict] = []  # [{"action","args","obs","ok","rows"}]
    rejected: list[dict] = []

    # ---------- 阶段 1：一次性计划
    system = PLAN_SYSTEM_TMPL.format(catalog=catalog, max_steps=settings.agent_max_steps)
    out.rounds = 1
    with tr.step("plan") as s:
        try:
            res = chat_llm().complete(system, f"用户问题：{question}", temperature=0.1,
                                      max_tokens=500, json_mode=True)
            out.llm_calls += 1
            raw = parse_json_block(res.text)
            s.detail = {"thought": raw.get("thought", ""), "usage": res.usage}
        except Exception as e:
            s.ok = False
            s.error = str(e)
            out.answer = f"Agent 规划失败：{e}"
            out.refusal = True
            return

    steps, rejected = _parse_plan(raw, seen, settings.agent_max_steps)
    if not steps:
        # 模型认为不用查数据，直接收尾（用 answer 里的内容，没有就再问一次）
        out.answer = (raw.get("answer") or "").strip()
        if not out.answer:
            out.answer = _answer(question, [], tr, out)
        out.steps.append(AgentStep(idx=1, thought=raw.get("thought", ""), action="final", ok=True))
        return

    out.steps.append(AgentStep(idx=1, thought=raw.get("thought", ""), action="plan",
                               args={"steps": steps},
                               observation="；".join(f"{i + 1}.{st['action']}" for i, st in enumerate(steps)),
                               ok=True))

    # ---------- 阶段 2：并发执行
    writes = [st for st in steps if TOOLS[st["action"]].kind == "write"]
    reads = [st for st in steps if TOOLS[st["action"]].kind == "read"]

    t0 = time.perf_counter()
    results = _run_batch(reads, settings.agent_tool_timeout)
    wall_read = int((time.perf_counter() - t0) * 1000)
    for st, res in zip(reads, results):
        _record(out, st, res, stage=2)
        observations.append({"action": st["action"], "args": st["args"],
                             "obs": res.observation(max_rows=6), "ok": res.ok, "rows": res.row_count})
    if reads:
        with tr.step(f"tools_x{len(reads)}") as s:
            s.detail = {"wall_ms": wall_read, "sum_ms": sum(r.ms for r in results)}

    # ---------- 阶段 2b：写操作（干跑 + 挂起）
    if writes:
        w = writes[0]
        if not allow_write:
            obs = "写操作当前被禁用（AI_ALLOW_WRITE=false），只能给出建议，不能执行。"
            out.steps.append(AgentStep(idx=2, thought="", action=w["action"], args=w["args"],
                                       observation=obs, ok=False, error="写操作禁用"))
            out.answer = f"{obs}\n" + _answer(question, observations, tr, out)
            return
        dry = _call_tool_with_timeout(TOOLS[w["action"]], w["args"], settings.agent_tool_timeout)
        out.steps.append(AgentStep(idx=2, thought="", action=w["action"], args=w["args"],
                                   observation=dry.observation(), ok=dry.ok, error=dry.error))
        if w["action"] not in out.used_tools:
            out.used_tools.append(w["action"])
        if dry.ok:
            out.pending_action = {
                "tool": w["action"], "args": w["args"], "preview": dry.observation(),
                "rows": dry.rows, "columns": dry.columns,
            }
            context = _render_observations(observations)
            out.answer = (
                (f"取数结果：\n{context}\n\n" if context else "")
                + f"这一步需要你确认后才会执行：\n{dry.observation()}\n\n"
                "确认无误请点「确认执行」，否则取消。"
            )
        else:
            out.answer = f"准备写操作时出错：{dry.error}"
        return

    # ---------- 阶段 3：失败/全空 → 补一轮
    broken = [o for o in observations if not o["ok"]]
    all_empty = observations and all(o["rows"] == 0 for o in observations if o["ok"])
    if broken or all_empty:
        out.repaired = True
        out.rounds = 2
        extra = _repair(question, catalog, observations, rejected, seen, allow_write, tr, out)
        if extra:
            observations.extend(extra)

    # ---------- 阶段 4：汇总回答
    out.answer = _answer(question, observations, tr, out)
    out.steps.append(AgentStep(idx=out.rounds, thought="", action="final", ok=True))


def _repair(question, catalog, observations, rejected, seen, allow_write, tr, out) -> list[dict]:
    """补查：只把失败/空结果和已拒绝的步骤给模型，让它补最少的查询。"""
    context = _render_observations(observations)
    problems = [o["action"] + "：" + ("失败 " + o["obs"][:120] if not o["ok"] else "返回 0 行")
                for o in observations if not o["ok"] or o["rows"] == 0]
    if rejected:
        problems += [f"{r['action']} 未执行（{r['obs']}）" for r in rejected]
    user = (
        f"用户问题：{question}\n\n已执行的结果：\n{context}\n\n"
        f"有问题的步骤：\n" + "\n".join("- " + p for p in problems) +
        "\n\n请补查必要的数据，或输出空 plan 表示数据已够。"
    )
    system = REPAIR_SYSTEM_TMPL.format(catalog=catalog)
    with tr.step("repair_plan") as s:
        try:
            res = chat_llm().complete(system, user, temperature=0.1, max_tokens=700, json_mode=True)
            out.llm_calls += 1
            raw = parse_json_block(res.text)
            s.detail = {"thought": raw.get("thought", ""), "usage": res.usage}
        except Exception as e:
            s.ok = False
            s.error = str(e)
            return []

    steps, more_rejected = _parse_plan(raw, seen, settings.agent_max_steps)
    rejected.extend(more_rejected)
    if not steps:
        return []
    results = _run_batch(steps, settings.agent_tool_timeout)
    added = []
    for st, r in zip(steps, results):
        _record(out, st, r, stage=3)
        added.append({"action": st["action"], "args": st["args"],
                      "obs": r.observation(), "ok": r.ok, "rows": r.row_count})
    return added


def _record(out: AgentResult, step: dict, res: ToolResult, stage: int) -> None:
    out.steps.append(AgentStep(
        idx=stage, thought="", action=step["action"], args=step["args"],
        observation=res.observation(max_rows=6), ok=res.ok, ms=res.ms, error=res.error,
    ))
    if step["action"] not in out.used_tools:
        out.used_tools.append(step["action"])


def _answer(question: str, observations: list[dict], tr, out: AgentResult) -> str:
    if not observations:
        return "这个问题不需要查数，或者问题描述不足以定位数据。可以补充仓库、货主、时间范围再问一次。"
    user = f"用户问题：{question}\n\n已取到的数据：\n{_render_observations(observations)}"
    with tr.step("answer") as s:
        try:
            res = chat_llm().complete(ANSWER_SYSTEM, user, temperature=0.2, max_tokens=500)
            out.llm_calls += 1
            s.detail = {"usage": res.usage}
            return res.text.strip()
        except Exception as e:
            s.ok = False
            s.error = str(e)
            return f"数据已取到，但生成结论失败：{e}\n\n原始结果：\n{_render_observations(observations)}"


def _render_observations(observations: list[dict]) -> str:
    blocks = []
    for i, o in enumerate(observations, 1):
        if not o["ok"]:
            blocks.append(f"[{i}] {o['action']} 执行失败：{o['obs'][:200]}")
            continue
        blocks.append(
            f"[{i}] {o['action']} 参数 {json.dumps(o['args'], ensure_ascii=False)}\n{o['obs']}"
        )
    return "\n\n".join(blocks)


# ---------------------------------------------------------------- ReAct 兜底
def _run_react(question: str, allow_write: bool, tr, out: AgentResult) -> None:
    """批量 ReAct。保留它是因为排查问题时能看到"模型每步在想什么"，
    但默认不走这条路 —— 实测轮数降不下来。"""
    catalog = tool_catalog(for_prompt=True, allow_write=allow_write)
    system = REACT_SYSTEM_TMPL.format(catalog=catalog, max_rounds=settings.agent_max_steps)
    history: list[dict] = []
    seen: set[str] = set()

    for rnd in range(1, settings.agent_max_steps + 1):
        out.rounds = rnd
        with tr.step(f"plan#{rnd}") as s:
            try:
                res = chat_llm().complete(system, _render_react_history(history, question),
                                          temperature=0.1, max_tokens=900, json_mode=True)
                out.llm_calls += 1
                raw = parse_json_block(res.text)
                s.detail = {"thought": raw.get("thought", ""), "usage": res.usage}
            except Exception as e:
                s.ok = False
                s.error = str(e)
                out.answer = f"Agent 规划失败：{e}"
                out.refusal = True
                return

        action = (raw.get("action") or "").strip()
        answer = (raw.get("answer") or "").strip()
        acts = raw.get("actions")
        if action == "final" or (not acts and not action and answer):
            out.answer = answer or "（没有生成结论）"
            out.steps.append(AgentStep(idx=rnd, thought=raw.get("thought", ""), action="final", ok=True))
            return

        pseudo = {"plan": acts if isinstance(acts, list) else
                  ([{"action": action, "args": raw.get("args") or {}}] if action else [])}
        steps, rejected = _parse_plan(pseudo, seen, settings.agent_batch_max)
        round_log = [{"action": r["action"], "args": r["args"], "obs": r["obs"]} for r in rejected]
        if not steps:
            history.append({"round": rnd, "calls": round_log or [
                {"action": "（空）", "args": {}, "obs": "没有给出动作，请给工具调用或 final"}]})
            continue

        writes = [st for st in steps if TOOLS[st["action"]].kind == "write"]
        reads = [st for st in steps if TOOLS[st["action"]].kind == "read"]
        for st, res in zip(reads, _run_batch(reads, settings.agent_tool_timeout)):
            _record(out, st, res, stage=rnd)
            round_log.append({"action": st["action"], "args": st["args"], "obs": res.observation(max_rows=6)})

        if writes:
            w = writes[0]
            if not allow_write:
                obs = "写操作当前被禁用（AI_ALLOW_WRITE=false），只能给出建议，不能执行。"
                round_log.append({"action": w["action"], "args": w["args"], "obs": obs})
                history.append({"round": rnd, "calls": round_log})
                continue
            dry = _call_tool_with_timeout(TOOLS[w["action"]], w["args"], settings.agent_tool_timeout)
            out.steps.append(AgentStep(idx=rnd, action=w["action"], args=w["args"],
                                       observation=dry.observation(), ok=dry.ok, error=dry.error))
            if dry.ok:
                out.pending_action = {"tool": w["action"], "args": w["args"],
                                      "preview": dry.observation(), "rows": dry.rows,
                                      "columns": dry.columns}
                out.answer = f"这一步需要你确认后才会执行：\n{dry.observation()}\n\n确认无误请点「确认执行」。"
            else:
                out.answer = f"准备写操作时出错：{dry.error}"
            return
        history.append({"round": rnd, "calls": round_log})

    summary = _render_react_history(history, question)
    try:
        res = chat_llm().complete(
            "你是仓储运营助手，根据已获得的数据给出结论，不要编造数字，不要调用工具。",
            summary + "\n\n请直接给出结论。", temperature=0.2, max_tokens=400,
        )
        out.llm_calls += 1
        out.answer = res.text.strip()
    except Exception:
        out.answer = "已达到最大轮数，信息不足以给出完整结论。可以缩小问题范围再问一次。"


def _render_react_history(history: list[dict], question: str) -> str:
    if not history:
        return f"用户问题：{question}\n\n请决定第一步做什么。"
    blocks = []
    for h in history:
        lines = []
        for c in h["calls"]:
            lines.append(
                f"- 调用 {c['action']}，参数 {json.dumps(c['args'], ensure_ascii=False)}\n"
                f"  结果：\n{_indent(c['obs'])}"
            )
        blocks.append(f"第 {h['round']} 轮：\n" + "\n".join(lines))
    blocks.append(f"用户问题：{question}\n\n基于以上结果，决定下一轮动作或给出最终答案。")
    return "\n\n".join(blocks)


def _indent(text: str, pad: str = "  ") -> str:
    return "\n".join(pad + line for line in text.splitlines())
