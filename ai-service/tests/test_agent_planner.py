"""Agent 编排的单元测试：不调模型，只测那些"错了会静默变慢/越权"的逻辑。

覆盖四类：
    1. 计划清洗：未知工具、重复调用、写操作排序与去重、步数截断
    2. 并发执行：结果顺序与入参一致、总耗时是 max 不是 sum
    3. 身份隔离：并发时一个请求的身份不会串到另一个请求（这是越权）
    4. 观察结果：截断说明必须让模型知道"是截断不是没有"

跑法：pytest -q tests/test_agent_planner.py
"""

from __future__ import annotations

import threading
import time

import pytest

from app.agent import planner
from app.agent.tools import TOOLS, ToolResult, ToolSpec, _CURRENT_PRINCIPAL
from app.nl2sql.scope import Principal


# ---------------------------------------------------------------- 计划清洗
def test_parse_plan_drops_unknown_tool():
    raw = {"plan": [{"action": "drop_database", "args": {}},
                    {"action": "query_alerts", "args": {"days": 3}}]}
    ok, rejected = planner._parse_plan(raw, set(), max_steps=5)
    assert [s["action"] for s in ok] == ["query_alerts"]
    assert any(r["action"] == "drop_database" for r in rejected)


def test_parse_plan_dedups_same_args():
    raw = {"plan": [{"action": "query_alerts", "args": {"days": 7}},
                    {"action": "query_alerts", "args": {"days": 7}}]}
    ok, rejected = planner._parse_plan(raw, set(), max_steps=5)
    assert len(ok) == 1
    assert len(rejected) == 1


def test_parse_plan_keeps_different_args():
    raw = {"plan": [{"action": "query_alerts", "args": {"days": 7}},
                    {"action": "query_alerts", "args": {"days": 30}}]}
    ok, _ = planner._parse_plan(raw, set(), max_steps=5)
    assert len(ok) == 2


def test_parse_plan_puts_write_last():
    raw = {"plan": [
        {"action": "create_replenishment_task", "args": {"product_code": "SKU-1", "quantity": 5}},
        {"action": "query_inventory", "args": {"owner": "SIM"}},
    ]}
    ok, _ = planner._parse_plan(raw, set(), max_steps=5)
    assert [s["action"] for s in ok] == ["query_inventory", "create_replenishment_task"]


def test_parse_plan_keeps_only_one_write():
    raw = {"plan": [
        {"action": "query_inventory", "args": {}},
        {"action": "create_replenishment_task", "args": {"product_code": "A", "quantity": 1}},
        {"action": "register_shortage", "args": {"product_code": "B", "quantity": 2}},
    ]}
    ok, rejected = planner._parse_plan(raw, set(), max_steps=5)
    assert sum(1 for s in ok if TOOLS[s["action"]].kind == "write") == 1
    assert any("写操作一次只能一个" in r["obs"] for r in rejected)


def test_parse_plan_truncates_to_max_steps():
    raw = {"plan": [{"action": "query_orders", "args": {"days": d}} for d in range(1, 7)]}
    ok, _ = planner._parse_plan(raw, set(), max_steps=2)
    assert len(ok) == 2


def test_parse_plan_accepts_single_action_shape():
    """兼容旧写法：模型偶尔不给 plan 数组，直接给 action/args。"""
    ok, _ = planner._parse_plan({"action": "query_wave", "args": {"days": 3}}, set(), max_steps=5)
    assert ok[0]["action"] == "query_wave"


def test_parse_plan_filters_unknown_args():
    """工具参数要按白名单过滤，否则模型塞进来的键会变成 TypeError。"""
    raw = {"plan": [{"action": "query_alerts", "args": {"days": 3, "inject": "x"}}]}
    ok, _ = planner._parse_plan(raw, set(), max_steps=5)
    assert "inject" not in ok[0]["args"]


def test_parse_plan_respects_seen_set():
    seen = {planner._call_key("query_alerts", {"days": 7})}
    ok, rejected = planner._parse_plan(
        {"plan": [{"action": "query_alerts", "args": {"days": 7}}]}, seen, max_steps=5
    )
    assert not ok and rejected


# ---------------------------------------------------------------- 并发执行
@pytest.fixture()
def slow_tool():
    """塞一个睡 0.15s 的假工具，用来验证"并发而不是串行"。"""
    spec = ToolSpec(
        "_slow_probe", "慢工具", "read", "",
        {"tag": "标记"}, lambda tag="": _sleep_ret(tag),
    )
    TOOLS["_slow_probe"] = spec
    yield
    TOOLS.pop("_slow_probe", None)


def _sleep_ret(tag):
    time.sleep(0.15)
    return ToolResult(ok=True, summary=f"tag={tag}", columns=["tag"], rows=[[tag]], row_count=1)


def test_run_batch_is_concurrent(slow_tool):
    items = [{"action": "_slow_probe", "args": {"tag": str(i)}} for i in range(3)]
    t0 = time.perf_counter()
    out = planner._run_batch(items, timeout=5)
    wall = time.perf_counter() - t0
    # 串行要 0.45s；并发应当明显低于此
    assert wall < 0.35, f"批量执行没有并发：{wall:.2f}s"
    assert len(out) == 3


def test_run_batch_preserves_order(slow_tool):
    items = [{"action": "_slow_probe", "args": {"tag": t}} for t in ("a", "b", "c")]
    out = planner._run_batch(items, timeout=5)
    assert [r.rows[0][0] for r in out] == ["a", "b", "c"]


def test_run_batch_empty():
    assert planner._run_batch([], timeout=1) == []


# ---------------------------------------------------------------- 身份隔离
def test_principal_context_survives_thread_hop():
    """工作线程里必须还能拿到调用方身份，否则数据范围注入失效。"""
    p = Principal(user_id="u-42", name="货主运营", role="owner_ops", owner_ids=["7"])
    token = _CURRENT_PRINCIPAL.set(p)
    try:
        fut = planner._submit(_CURRENT_PRINCIPAL.get)
        got = fut.result(timeout=5)
    finally:
        _CURRENT_PRINCIPAL.reset(token)
    assert got.user_id == "u-42"
    assert got.owner_ids == ["7"]


def test_principal_isolated_between_concurrent_requests():
    """两个"请求"同时改身份，不能互相看到对方的 id —— 这是越权。"""
    seen: dict[str, str] = {}
    barrier = threading.Barrier(2)

    def worker(uid: str):
        token = _CURRENT_PRINCIPAL.set(Principal(user_id=uid, name=uid, role="owner_ops"))
        try:
            barrier.wait(timeout=5)
            fut = planner._submit(lambda: _CURRENT_PRINCIPAL.get().user_id)
            seen[uid] = fut.result(timeout=5)
        finally:
            _CURRENT_PRINCIPAL.reset(token)

    ts = [threading.Thread(target=worker, args=(u,)) for u in ("alice", "bob")]
    for t in ts:
        t.start()
    for t in ts:
        t.join(timeout=10)

    assert seen == {"alice": "alice", "bob": "bob"}


def test_principal_restored_after_run():
    """run() 退出后必须还原身份，否则同线程的下一个任务会继承错误的范围。"""
    original = _CURRENT_PRINCIPAL.get().user_id
    p = Principal(user_id="someone", name="x", role="admin")
    # 直接测包装层，不跑模型
    def fake_impl(question, principal, enable_write, on_step):
        return planner.AgentResult(answer="ok")

    old = planner._run_impl
    planner._run_impl = fake_impl
    try:
        planner.run("test", p)
    finally:
        planner._run_impl = old
    assert _CURRENT_PRINCIPAL.get().user_id == original


# ---------------------------------------------------------------- 观察结果
def test_observation_explains_truncation():
    res = ToolResult(
        ok=True, summary="查到 100 行", columns=["a"],
        rows=[[i] for i in range(100)], row_count=100,
    )
    text = res.observation(max_rows=6)
    assert "共 100 行" in text
    assert "截取前 6 行" in text
    # 必须明确告诉模型"不是数据只有 6 行"，否则它会拒答
    assert "不要因为看到 6 行就认为数据不全" in text


def test_observation_short_result_has_no_suffix():
    res = ToolResult(ok=True, summary="2 行", columns=["a"], rows=[[1], [2]], row_count=2)
    assert "截取" not in res.observation(max_rows=6)


def test_observation_error_is_readable():
    res = ToolResult(ok=False, summary="", error="SQL 校验未通过")
    assert "工具执行失败" in res.observation()
