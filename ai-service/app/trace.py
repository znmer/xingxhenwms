"""全链路审计：每一步的输入输出都落盘，出问题能复现。

落 SQLite 而不是业务库，因为：
  1. AI 服务对 WMS 只有只读权限，写审计日志不该破坏这个边界；
  2. 审计是 AI 自己的事，混进业务库反而难看。
"""

from __future__ import annotations

import json
import sqlite3
import threading
import time
import uuid
from dataclasses import asdict, dataclass, field
from pathlib import Path
from typing import Any

from app.config import BASE_DIR

DB_PATH = BASE_DIR / "data" / "trace.db"
_lock = threading.Lock()


@dataclass
class Step:
    name: str
    ok: bool = True
    latency_ms: int = 0
    detail: dict[str, Any] = field(default_factory=dict)
    error: str = ""


@dataclass
class Trace:
    id: str
    question: str
    kind: str = "query"
    principal: str = ""
    steps: list[Step] = field(default_factory=list)
    answer: str = ""
    sql: str = ""
    degraded: bool = False
    blocked_reason: str = ""
    created_at: float = field(default_factory=time.time)

    def step(self, name: str):
        return _StepCtx(self, name)

    @property
    def total_ms(self) -> int:
        return sum(s.latency_ms for s in self.steps)

    def to_dict(self) -> dict:
        d = asdict(self)
        d["total_ms"] = self.total_ms
        return d


class _StepCtx:
    def __init__(self, trace: Trace, name: str):
        self.trace = trace
        self.name = name
        self.detail: dict[str, Any] = {}

    def __enter__(self):
        self.t0 = time.perf_counter()
        return self

    def __exit__(self, exc_type, exc, tb):
        ms = int((time.perf_counter() - self.t0) * 1000)
        step = Step(
            name=self.name,
            ok=exc_type is None,
            latency_ms=ms,
            detail=self.detail,
            error=str(exc) if exc else "",
        )
        self.trace.steps.append(step)
        hook = getattr(self.trace, "_on_step", None)
        if hook:
            try:
                hook(step)
            except Exception:
                pass
        return False


def _conn() -> sqlite3.Connection:
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    c = sqlite3.connect(DB_PATH, check_same_thread=False)
    c.execute(
        """CREATE TABLE IF NOT EXISTS trace (
            id TEXT PRIMARY KEY, created_at REAL, kind TEXT, question TEXT,
            principal TEXT, sql TEXT, answer TEXT, degraded INTEGER,
            blocked_reason TEXT, total_ms INTEGER, steps TEXT
        )"""
    )
    c.execute("CREATE INDEX IF NOT EXISTS idx_trace_time ON trace(created_at)")
    return c


def new(question: str, kind: str = "query", principal: str = "") -> Trace:
    return Trace(id=uuid.uuid4().hex[:12], question=question, kind=kind, principal=principal)


def save(trace: Trace) -> None:
    with _lock:
        c = _conn()
        try:
            c.execute(
                "INSERT OR REPLACE INTO trace VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                (
                    trace.id,
                    trace.created_at,
                    trace.kind,
                    trace.question,
                    trace.principal,
                    trace.sql,
                    trace.answer,
                    int(trace.degraded),
                    trace.blocked_reason,
                    trace.total_ms,
                    json.dumps([asdict(s) for s in trace.steps], ensure_ascii=False),
                ),
            )
            c.commit()
        finally:
            c.close()


def get(trace_id: str) -> dict | None:
    c = _conn()
    try:
        row = c.execute(
            "SELECT id,created_at,kind,question,principal,sql,answer,degraded,blocked_reason,total_ms,steps "
            "FROM trace WHERE id=?",
            (trace_id,),
        ).fetchone()
    finally:
        c.close()
    if not row:
        return None
    keys = [
        "id", "created_at", "kind", "question", "principal", "sql",
        "answer", "degraded", "blocked_reason", "total_ms", "steps",
    ]
    d = dict(zip(keys, row))
    d["degraded"] = bool(d["degraded"])
    d["steps"] = json.loads(d["steps"] or "[]")
    return d


def recent(limit: int = 20) -> list[dict]:
    c = _conn()
    try:
        rows = c.execute(
            "SELECT id,created_at,kind,question,total_ms,degraded,blocked_reason "
            "FROM trace ORDER BY created_at DESC LIMIT ?",
            (limit,),
        ).fetchall()
    finally:
        c.close()
    keys = ["id", "created_at", "kind", "question", "total_ms", "degraded", "blocked_reason"]
    return [dict(zip(keys, r)) for r in rows]
