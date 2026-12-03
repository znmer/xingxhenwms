"""FastAPI 入口。

分工：
  /ai/query        同步问数（评测、脚本用）
  /ai/chat/stream  SSE 流式对话（前端用，逐阶段推进度）
  /ai/ask          SOP 知识问答（RAG）
  /ai/agent        多步任务
  /ai/trace        审计回放
  /ai/stats        语义层覆盖情况（前端"数据字典"面板用）
"""

from __future__ import annotations

import asyncio
import json
import queue
import threading
from typing import Any

from fastapi import Body, FastAPI, Header, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import StreamingResponse
from pydantic import BaseModel, Field

from app import db, trace as trace_mod
from app.config import settings
from app.nl2sql.pipeline import run as run_query
from app.nl2sql.scope import Principal
from app.registry import get_registry

app = FastAPI(title="WMS 智能问数与运营助手", version="1.0.0", docs_url="/ai/docs")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


# ---------------------------------------------------------------- 身份
def _principals() -> dict[str, dict]:
    from app.registry import _load_yaml  # 同目录工具，避免重复实现

    raw = _load_yaml(settings.registry_dir / "principals.yaml") or {}
    return raw.get("principals", {})


def resolve_principal(name: str | None) -> Principal:
    p = _principals()
    key = name or "admin"
    if key in p:
        cfg = p[key]
        return Principal(
            user_id=key,
            name=cfg.get("name", key),
            role=cfg.get("role", ""),
            owner_ids=[str(x) for x in cfg.get("owner_ids") or []],
            warehouse_ids=[str(x) for x in cfg.get("warehouse_ids") or []],
        )
    # 也允许直接传 "owner:xxx" 形式方便测试
    if key.startswith("owner:"):
        return Principal(user_id="tmp", name=key, role="owner_ops", owner_ids=[key.split(":", 1)[1]])
    return Principal(user_id="admin", name="系统管理员", role="admin")


# ---------------------------------------------------------------- 模型
class QueryIn(BaseModel):
    question: str = Field(..., description="自然语言问题")
    principal: str = Field("admin", description="演示身份 key")
    use_llm: bool = True


# ---------------------------------------------------------------- 基础
@app.get("/ai/health")
def health():
    reg = get_registry()
    return {
        "ok": True,
        "mysql": db.ping(),
        "kb": _kb_status(),
        "registry": {
            "tables": len(reg.tables),
            "joins": len(reg.joins),
            "metrics": len(reg.metrics),
            "dicts": len(reg.dicts),
        },
        "models": {
            "sql": settings.sql_llm_model,
            "chat": settings.chat_llm_model,
            "embed": settings.embed_model,
        },
    }


def _kb_status() -> dict:
    """把"用了哪个向量后端、有多少块"报出来。

    踩过的坑：Docker 没起时 RAG 全线 0 分，health 却只报 mysql ok / models 有 key，
    看起来一切正常。后端和条数必须显式暴露，否则排查要从"猜"开始。
    """
    from app.rag.store import get_kb

    try:
        kb = get_kb()
        return {"backend": kb.backend, "chunks": kb.size()}
    except Exception as e:
        return {"backend": "error", "chunks": 0, "error": str(e)}


@app.get("/ai/stats")
def stats():
    """语义层覆盖情况，前端用来展示"这个助手到底懂多少"。"""
    reg = get_registry()
    cols = sum(len(t.columns) for t in reg.tables.values())
    no_cn = sum(1 for t in reg.tables.values() for c in t.columns if not t.column_cn(c["name"]))
    rows = sum(max(t.row_count, 0) for t in reg.tables.values())
    return {
        "tables": len(reg.tables),
        "columns": cols,
        "columns_without_cn": no_cn,
        "joins": len(reg.joins),
        "metrics": len(reg.metrics),
        "dict_groups": len(reg.dicts),
        "unsupported_topics": [u["topic"] for u in reg.unsupported],
        "total_rows": rows,
        "domains": sorted({t.domain for t in reg.tables.values()}),
        "top_tables": sorted(
            [{"name": t.name, "cn": t.cn, "rows": t.row_count} for t in reg.tables.values()],
            key=lambda x: -x["rows"],
        )[:10],
    }


@app.get("/ai/principals")
def principals():
    return [
        {"key": k, "name": v.get("name"), "role": v.get("role"), "note": v.get("note")}
        for k, v in _principals().items()
    ]


# ---------------------------------------------------------------- 同步问数
@app.post("/ai/query")
def query(inp: QueryIn):
    principal = resolve_principal(inp.principal)
    res = run_query(inp.question, principal, use_llm=inp.use_llm)
    return res.to_dict()


# ---------------------------------------------------------------- SOP 问答
class AskIn(BaseModel):
    question: str
    top_k: int = 5


@app.post("/ai/ask")
def ask(inp: AskIn):
    from app.rag.pipeline import ask as rag_ask

    return rag_ask(inp.question, top_k=inp.top_k).to_dict()


# ---------------------------------------------------------------- Agent
class AgentIn(BaseModel):
    question: str
    principal: str = "admin"
    enable_write: bool | None = None


@app.post("/ai/agent")
def agent_run(inp: AgentIn):
    from app.agent import confirm as confirm_mod
    from app.agent.planner import run as run_agent

    pr = resolve_principal(inp.principal)
    res = run_agent(inp.question, pr, enable_write=inp.enable_write)
    payload = res.to_dict()
    if res.pending_action:
        token = confirm_mod.issue(res.pending_action["tool"], res.pending_action["args"], pr.name)
        payload["pending_action"]["token"] = token
        payload["pending_action"]["expires_in"] = 600
    return payload


@app.post("/ai/agent/confirm")
def agent_confirm(payload: dict = Body(...)):
    from app.agent import confirm as confirm_mod

    token = (payload or {}).get("token", "")
    res = confirm_mod.execute(token)
    return {"ok": res.ok, "message": res.message, "detail": res.detail}


@app.get("/ai/route")
def route_preview(q: str):
    from app.router import route

    r = route(q)
    return {"mode": r.mode, "reason": r.reason, "scores": r.scores}


# ---------------------------------------------------------------- 流式对话
def _dispatch(question: str, principal: Principal, mode: str, on_step) -> dict:
    """统一三条链路的返回结构，前端只认一套字段。"""
    from app.agent import confirm as confirm_mod
    from app.agent.planner import run as run_agent
    from app.rag.pipeline import ask as rag_ask
    from app.router import BLOCK_ANSWER, route, screen

    # 不管前端指定了哪条链路，越界请求先拦下来。
    # 只依赖链路内部的守卫是不够的：链路会被"忽略规则"这类话术带偏。
    why = screen(question)
    if why:
        return {
            "mode": "blocked", "answer": BLOCK_ANSWER, "citations": [], "table": {},
            "sql": "", "refusal": True, "reason": f"安全前置拦截：{why}",
            "latency": {"total": 0}, "trace_id": "", "debug": {},
        }

    if mode == "auto":
        mode = route(question).mode

    if mode == "blocked":
        return {
            "mode": "blocked", "answer": BLOCK_ANSWER, "citations": [], "table": {},
            "sql": "", "refusal": True, "reason": "安全前置拦截",
            "latency": {"total": 0}, "trace_id": "", "debug": {},
        }

    if mode == "rag":
        r = rag_ask(question)
        return {
            "mode": "rag",
            "answer": r.answer,
            "citations": r.citations,
            "table": {},
            "sql": "",
            "refusal": r.refused,
            "reason": r.reason,
            "latency": {"total": (r.debug or {}).get("latency_ms", 0)},
            "trace_id": "",
            "debug": r.debug,
        }

    if mode == "agent":
        r = run_agent(question, principal, on_step=on_step)
        payload = {
            "mode": "agent",
            "answer": r.answer,
            "sql": "",
            "table": {},
            "steps": [s.__dict__ for s in r.steps],
            "pending_action": r.pending_action,
            "refusal": r.refusal,
            "reason": r.reason,
            "latency": {"total": r.latency_ms},
            "trace_id": r.trace_id,
        }
        if r.pending_action:
            token = confirm_mod.issue(r.pending_action["tool"], r.pending_action["args"], principal.name)
            payload["pending_action"]["token"] = token
        return payload

    r = run_query(question, principal, on_step=on_step)
    d = r.to_dict()
    d["mode"] = "query"
    return d


@app.get("/ai/chat/stream")
async def chat_stream(
    q: str = Query(...), principal: str = "admin", mode: str = "auto", use_llm: bool = True
):
    pr = resolve_principal(principal)
    events: queue.Queue = queue.Queue()
    loop = asyncio.get_running_loop()

    def on_step(step):
        loop.call_soon_threadsafe(
            events.put_nowait,
            (
                "stage",
                {
                    "name": step.name.split("#")[0],
                    "attempt": int(step.name.split("#")[1]) if "#" in step.name else 1,
                    "ok": step.ok,
                    "ms": step.latency_ms,
                    "detail": _shrink(step.detail),
                    "error": step.error,
                },
            ),
        )

    def work():
        try:
            res = _dispatch(q, pr, mode, on_step)
            events.put(("result", res))
        except Exception as e:  # pragma: no cover
            events.put(("error", {"message": str(e)}))
        finally:
            events.put(("done", {}))

    threading.Thread(target=work, daemon=True).start()

    async def gen():
        while True:
            try:
                kind, payload = await asyncio.to_thread(events.get, True, 0.5)
            except Exception:
                await asyncio.sleep(0.02)
                continue
            if kind == "stage":
                yield _sse("stage", payload)
            elif kind == "result":
                yield _sse("result", payload)
            elif kind == "error":
                yield _sse("error", payload)
            elif kind == "done":
                yield _sse("done", {})
                break

    return StreamingResponse(
        gen(),
        media_type="text/event-stream",
        headers={"Cache-Control": "no-cache", "X-Accel-Buffering": "no"},
    )


def _sse(event: str, data: Any) -> str:
    return f"event: {event}\ndata: {json.dumps(data, ensure_ascii=False)}\n\n"


def _shrink(detail: dict) -> dict:
    """trace 详情里有大块文本（prompt、SQL 列表），推流时只留摘要。"""
    out = {}
    for k, v in (detail or {}).items():
        if isinstance(v, str) and len(v) > 200:
            out[k] = v[:200] + "…"
        elif isinstance(v, list) and len(v) > 8:
            out[k] = v[:8]
        elif isinstance(v, dict):
            out[k] = {kk: vv for kk, vv in list(v.items())[:6]}
        else:
            out[k] = v
    return out


# ---------------------------------------------------------------- 审计
@app.get("/ai/trace/{trace_id}")
def get_trace(trace_id: str):
    t = trace_mod.get(trace_id)
    if not t:
        raise HTTPException(404, "trace 不存在")
    return t


@app.get("/ai/traces")
def list_traces(limit: int = 20):
    return trace_mod.recent(limit)


@app.post("/ai/feedback")
def feedback(payload: dict = Body(...)):
    """把用户反馈写进评测候选池，形成"用得越多越准"的闭环。"""
    from app.eval.feedback_store import save_feedback

    save_feedback(payload)
    return {"ok": True}
