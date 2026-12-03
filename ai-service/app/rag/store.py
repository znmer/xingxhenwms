"""知识库：向量存储 + BM25 内存索引 + RRF 融合 + rerank。

为什么是"混合"而不是只做向量：
  仓库 SOP 里有大量专有词（"短收""超收""FEFO""分配失败"），
  向量对这类词的区分度远不如字面匹配；反过来，用户用口语问（"货少到了怎么办"）
  时，字面匹配又全落空。两路召回互补，再用 rerank 收敛，是这里成本最低的稳妥解法。

为什么有两个向量后端（2026-12-02 加）：
  生产用 pgvector（HNSW，语料涨到十万级也不用改代码）；但它要一个 Postgres 容器，
  Docker 没起时整条 RAG 链路直接 0 分，而且报错是 `connection timeout`，
  看起来像代码 BUG。语料只有几十到几百块时，numpy 暴力余弦 <1ms 且**比 HNSW 更准**
  （近似索引会漏召），所以加一个 SQLite + numpy 后端做零依赖降级。
  `VECTOR_BACKEND=auto` 时优先 pg、连不上自动落 SQLite，并在日志里说清楚落到了哪。
"""

from __future__ import annotations

import hashlib
import sqlite3
import threading
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from rank_bm25 import BM25Okapi

from app.config import BASE_DIR, settings
from app.llm import embedder, reranker
from app.rag.splitter import Chunk
from app.tokenizer import tokenize as tokenize_cn

_SCHEMA_PG = """
CREATE EXTENSION IF NOT EXISTS vector;
CREATE TABLE IF NOT EXISTS kb_chunk (
    cid        TEXT PRIMARY KEY,
    doc        TEXT NOT NULL,
    section    TEXT NOT NULL,
    path       TEXT NOT NULL,
    ord        INT  NOT NULL,
    content    TEXT NOT NULL,
    embedding  vector(%d)
);
CREATE INDEX IF NOT EXISTS idx_kb_chunk_doc ON kb_chunk(doc);
"""

_SCHEMA_SQLITE = """
CREATE TABLE IF NOT EXISTS kb_chunk (
    cid       TEXT PRIMARY KEY,
    doc       TEXT NOT NULL,
    section   TEXT NOT NULL,
    path      TEXT NOT NULL,
    ord       INTEGER NOT NULL,
    content   TEXT NOT NULL,
    embedding BLOB NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_kb_chunk_doc ON kb_chunk(doc);
"""


@dataclass
class Hit:
    chunk: Chunk
    score: float          # RRF 融合分，只用于排序参考
    source: str = ""      # vector / bm25 / both
    rerank_score: float | None = None
    vec_sim: float = 0.0  # 嵌入余弦，跨供应商可比，门控用它
    rerank_source: str = ""  # api / none


def _vec_literal(vec: list[float]) -> str:
    return "[" + ",".join(f"{x:.6f}" for x in vec) + "]"


def _to_blob(vec: list[float]) -> bytes:
    return np.asarray(vec, dtype=np.float32).tobytes()


def _from_blob(blob: bytes) -> np.ndarray:
    return np.frombuffer(blob, dtype=np.float32)


def _l2norm(m: np.ndarray) -> np.ndarray:
    n = np.linalg.norm(m, axis=-1, keepdims=True)
    return m / np.where(n == 0, 1.0, n)


def _index_text(path: str, text: str) -> str:
    """索引用的文本 = 标题路径 + 正文。

    标题是最强的主题信号，但原来只索引了正文 —— 于是「库存三段量分别指什么」
    召不回标题就叫「库存三段量」的那一节，因为正文里根本没出现这四个字。
    展示给模型的仍是原文，只有建索引时拼标题。
    """
    return f"{path}\n{text}"


class KB:
    def __init__(self):
        self._lock = threading.Lock()
        self._chunks: list[Chunk] = []
        self._bm25: BM25Okapi | None = None
        self._version = ""
        # 向量检索的内存副本（sqlite 后端用；pg 后端只是不填）
        self._cids: list[str] = []
        self._mat: np.ndarray | None = None
        self._backend: str | None = None
        self._sqlite_path: Path = Path(settings.kb_sqlite_path) if settings.kb_sqlite_path else BASE_DIR / "data" / "kb.sqlite3"

    # ---------------- 后端选择 ----------------
    @property
    def backend(self) -> str:
        """当前实际用的后端。探测一次后缓存，避免每次检索都去试连。

        auto 的判定是「Postgres 连得上**且里面已经有索引**」才用 pg：
        只判连接会让"Docker 起来了但库是空的"变成检索 0 结果，
        而这种空结果不会报错，只会让答非所问，比报错更难查。
        """
        if self._backend:
            return self._backend
        want = (settings.vector_backend or "auto").lower()
        if want in ("sqlite", "lite"):
            self._backend = "sqlite"
            return self._backend
        if want in ("pg", "postgres", "pgvector"):
            if not self._pg_ok():
                raise RuntimeError(
                    f"VECTOR_BACKEND={want} 但连不上 Postgres（{settings.pg_dsn}）。"
                    "请确认容器已启动，或改成 VECTOR_BACKEND=sqlite。"
                )
            self._backend = "pg"
            return self._backend
        # auto
        self._backend = "pg" if (self._pg_ok() and self._pg_count() > 0) else "sqlite"
        return self._backend

    def _write_backend(self) -> str:
        """建索引时用哪个后端：pg 能连就写 pg（含首次建库），否则 sqlite。"""
        want = (settings.vector_backend or "auto").lower()
        if want in ("sqlite", "lite"):
            return "sqlite"
        if self._pg_ok():
            return "pg"
        if want in ("pg", "postgres", "pgvector"):
            raise RuntimeError(f"VECTOR_BACKEND={want} 但连不上 Postgres（{settings.pg_dsn}）")
        return "sqlite"

    def _pg_ok(self) -> bool:
        try:
            import psycopg  # 延迟导入：没装驱动时也要能用 SQLite 后端
        except Exception:
            return False
        try:
            with psycopg.connect(settings.pg_dsn, connect_timeout=2) as c:
                with c.cursor() as cur:
                    cur.execute("SELECT 1")
                    cur.fetchone()
            return True
        except Exception:
            return False

    def _pg_count(self) -> int:
        try:
            with self._pg() as c, c.cursor() as cur:
                cur.execute("SELECT COUNT(*) AS n FROM kb_chunk")
                return int(cur.fetchone()["n"])
        except Exception:
            return 0

    # ---------------- 连接 ----------------
    def _pg(self):
        import psycopg
        from psycopg.rows import dict_row

        return psycopg.connect(settings.pg_dsn, connect_timeout=5, row_factory=dict_row)

    def _lite(self) -> sqlite3.Connection:
        self._sqlite_path.parent.mkdir(parents=True, exist_ok=True)
        c = sqlite3.connect(self._sqlite_path, check_same_thread=False)
        c.row_factory = sqlite3.Row
        return c

    def init_schema(self):
        if self.backend == "pg":
            with self._pg() as c:
                with c.cursor() as cur:
                    cur.execute(_SCHEMA_PG % settings.embed_dim)
                c.commit()
        else:
            with self._lite() as c:
                c.executescript(_SCHEMA_SQLITE)

    def size(self) -> int:
        try:
            if self.backend == "pg":
                with self._pg() as c, c.cursor() as cur:
                    cur.execute("SELECT COUNT(*) AS n FROM kb_chunk")
                    return int(cur.fetchone()["n"])
            with self._lite() as c:
                return int(c.execute("SELECT COUNT(*) FROM kb_chunk").fetchone()[0])
        except Exception:
            return 0

    def describe(self) -> str:
        return f"{self.backend}:{self.size()}chunk" + (
            f" ({self._sqlite_path})" if self.backend == "sqlite" else ""
        )

    # ---------------- 建索引 ----------------
    def rebuild(self, chunks: list[Chunk], batch: int = 10) -> dict:
        # 先定后端再建表：auto 模式下"pg 能连"就该写 pg，否则会写进 sqlite
        # 而检索又按 pg 判空落到 sqlite，看起来像改了语料没生效。
        self._backend = self._write_backend()
        self.init_schema()
        vectors: list[list[float]] = []
        for i in range(0, len(chunks), batch):
            part = [_index_text(c.path, c.text) for c in chunks[i : i + batch]]
            vectors.extend(embedder().embed(part))

        if self.backend == "pg":
            with self._pg() as c:
                with c.cursor() as cur:
                    cur.execute("TRUNCATE kb_chunk")
                    for ch, vec in zip(chunks, vectors):
                        cur.execute(
                            "INSERT INTO kb_chunk(cid,doc,section,path,ord,content,embedding) "
                            "VALUES (%s,%s,%s,%s,%s,%s,%s::vector)",
                            (ch.cid, ch.doc, ch.section, ch.path, ch.order, ch.text, _vec_literal(vec)),
                        )
                c.commit()
        else:
            with self._lite() as c:
                c.execute("DELETE FROM kb_chunk")
                c.executemany(
                    "INSERT INTO kb_chunk(cid,doc,section,path,ord,content,embedding) VALUES (?,?,?,?,?,?,?)",
                    [(ch.cid, ch.doc, ch.section, ch.path, ch.order, ch.text, _to_blob(vec))
                     for ch, vec in zip(chunks, vectors)],
                )
                c.commit()

        self._refresh_bm25(force=True)
        return {"chunks": len(chunks), "docs": len({c.doc for c in chunks}), "backend": self.backend}

    def ensure_loaded(self) -> bool:
        """启动时如果库里有数据，把 chunk 载入内存建 BM25。"""
        if self._bm25 is not None:
            return True
        self._refresh_bm25()
        return self._bm25 is not None

    def _fetch_all(self):
        sql = "SELECT cid,doc,section,path,ord,content FROM kb_chunk ORDER BY doc,ord"
        if self.backend == "pg":
            with self._pg() as c, c.cursor() as cur:
                cur.execute(sql)
                return cur.fetchall()
        with self._lite() as c:
            return [dict(r) for r in c.execute(sql).fetchall()]

    def _refresh_bm25(self, force: bool = False):
        try:
            rows = self._fetch_all()
        except Exception:
            return
        if not rows:
            return
        version = hashlib.md5(
            "|".join(r["cid"] + r["content"][:20] for r in rows).encode()
        ).hexdigest()
        if not force and version == self._version and self._bm25 is not None:
            return
        with self._lock:
            self._chunks = [
                Chunk(doc=r["doc"], section=r["section"], path=r["path"], text=r["content"], order=r["ord"])
                for r in rows
            ]
            self._bm25 = BM25Okapi([tokenize_cn(_index_text(c.path, c.text)) for c in self._chunks])
            self._version = version
        if self.backend == "sqlite":
            self._load_matrix()

    # ---------------- 检索 ----------------
    def _load_matrix(self):
        """SQLite 后端把向量全载入内存：几百块 × 1024 维 ≈ 几 MB，暴力余弦足够快。

        比近似索引更准 —— HNSW 会漏召，这里不会。语料上十万块时才需要换回 pgvector。
        """
        with self._lite() as c:
            rows = c.execute("SELECT cid, embedding FROM kb_chunk ORDER BY doc,ord").fetchall()
        if not rows:
            self._mat = None
            return
        self._cids = [r["cid"] for r in rows]
        mat = np.vstack([_from_blob(r["embedding"]) for r in rows])
        self._mat = _l2norm(mat).astype(np.float32)

    def _vector_search(self, question: str, k: int = 20) -> list[tuple[str, float]]:
        qvec = embedder().embed([question])[0]
        if self.backend == "pg":
            qv = _vec_literal(qvec)
            with self._pg() as c, c.cursor() as cur:
                cur.execute(
                    "SELECT cid, 1 - (embedding <=> %s::vector) AS sim FROM kb_chunk "
                    "ORDER BY embedding <=> %s::vector LIMIT %s",
                    (qv, qv, k),
                )
                return [(r["cid"], float(r["sim"])) for r in cur.fetchall()]

        if self._mat is None:
            self._load_matrix()
        if self._mat is None or not self._cids:
            return []
        q = _l2norm(np.asarray([qvec], dtype=np.float32))[0]
        sims = self._mat @ q
        top = np.argsort(-sims)[:k]
        return [(self._cids[i], float(sims[i])) for i in top]

    def _bm25_search(self, question: str, k: int = 20) -> list[tuple[str, float]]:
        if self._bm25 is None:
            return []
        scores = self._bm25.get_scores(tokenize_cn(question))
        idx = np.argsort(-scores)[:k]
        return [(self._chunks[i].cid, float(scores[i])) for i in idx if scores[i] > 0]

    def search(self, question: str, k: int = 5, rrf_k: int = 60) -> list[Hit]:
        from app.rag.expand import expand

        self.ensure_loaded()
        # 召回用扩张后的 query（补术语），rerank 用原句（保留用户真实意图）
        q_expanded = expand(question)
        vec = self._vector_search(q_expanded, 20)
        bm = self._bm25_search(q_expanded, 20)
        by_id = {c.cid: c for c in self._chunks}

        fused: dict[str, dict] = {}
        for rank, (cid, sim) in enumerate(vec):
            fused.setdefault(cid, {"rrf": 0.0, "vec": sim, "src": set()})
            fused[cid]["rrf"] += 1.0 / (rrf_k + rank + 1)
            fused[cid]["src"].add("vector")
        for rank, (cid, s) in enumerate(bm):
            # BM25 的绝对分不可比，但"进了前 20"是可比信号，所以只给 RRF 位次分；
            # vec 保留向量余弦给门控用（没有向量命中时为 0）。
            fused.setdefault(cid, {"rrf": 0.0, "vec": 0.0, "src": set()})
            fused[cid]["rrf"] += 1.0 / (rrf_k + rank + 1)
            fused[cid]["src"].add("bm25")

        cands = sorted(fused.items(), key=lambda x: -x[1]["rrf"])[:12]
        hits = [
            Hit(
                chunk=by_id[cid],
                score=info["rrf"],
                source="+".join(sorted(info["src"])),
                rerank_score=None,
                vec_sim=info["vec"],
            )
            for cid, info in cands
            if cid in by_id
        ]
        if not hits:
            return []

        # rerank 收敛到 top-k。**不可用时退化为融合序**，绝不编造分数：
        # 编造会让下游的"低分拒答"永远不触发。
        ranked = reranker().rerank(question, [h.chunk.text for h in hits], top_n=k)
        if ranked is None:
            for h in hits:
                h.rerank_source = "none"
            return hits[:k]

        out: list[Hit] = []
        for idx, score in ranked:
            if idx < 0 or idx >= len(hits):
                continue
            h = hits[idx]
            h.rerank_score = score
            h.rerank_source = "api"
            out.append(h)
        return out or hits[:k]


_kb: KB | None = None


def get_kb() -> KB:
    global _kb
    if _kb is None:
        _kb = KB()
    return _kb
