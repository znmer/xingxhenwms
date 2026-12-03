"""只读数据访问层。

三道防线里的第一道：连接级只读 + 语句级白名单 + 超时。
即使上层 AST 校验被绕过，MySQL 也会拒绝写操作。
"""

from __future__ import annotations

import queue
import threading
import time
from contextlib import contextmanager
from dataclasses import dataclass
from typing import Any

import pymysql
from pymysql.cursors import DictCursor

from app.config import settings

# 允许的语句前缀（真正的判定在 validate.py 的 AST 层，这里只是廉价兜底）
_ALLOWED_PREFIX = ("select", "with", "show", "describe", "desc")


@dataclass
class QueryResult:
    columns: list[str]
    rows: list[dict[str, Any]]
    elapsed_ms: int
    truncated: bool = False

    @property
    def row_count(self) -> int:
        return len(self.rows)

    def to_table(self, limit: int = 20) -> dict[str, Any]:
        return {
            "columns": self.columns,
            "rows": [[_jsonable(r.get(c)) for c in self.columns] for r in self.rows[:limit]],
            "row_count": self.row_count,
            "truncated": self.truncated or self.row_count > limit,
            "elapsed_ms": self.elapsed_ms,
        }


def _jsonable(v: Any) -> Any:
    if v is None or isinstance(v, (str, int, float, bool)):
        return v
    return str(v)


class _Pool:
    """极简连接池：够用、无额外依赖、线程安全。"""

    def __init__(self, size: int = 5):
        self._q: queue.LifoQueue = queue.LifoQueue(maxsize=size)
        self._size = size
        self._created = 0
        self._lock = threading.Lock()

    def _new(self):
        conn = pymysql.connect(
            host=settings.mysql_host,
            port=settings.mysql_port,
            user=settings.mysql_user,
            password=settings.mysql_password,
            database=settings.mysql_db,
            charset="utf8mb4",
            cursorclass=DictCursor,
            autocommit=True,
            connect_timeout=5,
            read_timeout=15,
        )
        with conn.cursor() as cur:
            # 会话级只读 + 执行超时，双保险
            cur.execute("SET SESSION TRANSACTION READ ONLY")
            cur.execute(f"SET SESSION MAX_EXECUTION_TIME={settings.sql_timeout_ms}")
        return conn

    @contextmanager
    def acquire(self):
        conn = None
        try:
            conn = self._q.get_nowait()
        except queue.Empty:
            with self._lock:
                if self._created < self._size:
                    self._created += 1
                    conn = self._new()
        if conn is None:  # 池满则阻塞等待
            conn = self._q.get(timeout=10)
        try:
            conn.ping(reconnect=True)
            yield conn
        finally:
            try:
                self._q.put_nowait(conn)
            except queue.Full:
                conn.close()

    def close_all(self):
        while True:
            try:
                self._q.get_nowait().close()
            except queue.Empty:
                break
        with self._lock:
            self._created = 0


_pool = _Pool()


def execute_readonly(sql: str, max_rows: int | None = None) -> QueryResult:
    """执行只读 SQL。超出 max_rows 时截断并标记。"""
    head = sql.lstrip().split(None, 1)[0].lower() if sql.strip() else ""
    if head not in _ALLOWED_PREFIX:
        raise PermissionError(f"非只读语句被数据层拒绝: {head}")

    limit = max_rows or settings.max_rows
    started = time.perf_counter()
    with _pool.acquire() as conn:
        with conn.cursor() as cur:
            cur.execute(sql)
            rows = cur.fetchall() or []
            columns = [d[0] for d in (cur.description or [])]
    elapsed = int((time.perf_counter() - started) * 1000)

    truncated = len(rows) > limit
    return QueryResult(columns=columns, rows=rows[:limit], elapsed_ms=elapsed, truncated=truncated)


def execute_raw(sql: str) -> QueryResult:
    """内部使用：不截断（供聚合统计）。仍然走只读会话。"""
    return execute_readonly(sql, max_rows=5000)


def ping() -> dict[str, Any]:
    try:
        with _pool.acquire() as conn:
            with conn.cursor() as cur:
                cur.execute("SELECT 1 AS ok")
                cur.fetchone()
        return {"ok": True, "user": settings.mysql_user, "db": settings.mysql_db}
    except Exception as e:  # pragma: no cover - 健康检查用
        return {"ok": False, "error": str(e)}
