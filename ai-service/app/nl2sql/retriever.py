"""Schema 检索：把 32 张表收敛到 Top-5 候选。

为什么不用纯向量检索：
    wms_inventory 和 wms_inventory_trans 的语义向量几乎分不开；
    而用户问「临期批次」时，真正的强信号是列名 expiry_date 和值样例里的货主名/仓库名。
所以走三路信号加权：
    ① 表级语料 BM25（人工写的表描述 + 别名 + 列中文名）
    ② 列级命中（问句词 → 列中文名/同义词）
    ③ 值级命中（问句里出现的仓库名、货主名、状态中文）
再叠加 ④ 指标命中（问「发货及时率」时，口径表直接指明哪张表）。
"""

from __future__ import annotations

import re
from dataclasses import dataclass, field

import numpy as np
from rank_bm25 import BM25Okapi

from app.registry import Registry, TableSpec, get_registry
from app.tokenizer import tokenize  # noqa: F401  统一领域分词


@dataclass
class Candidate:
    table: str
    score: float = 0.0
    reasons: dict[str, float] = field(default_factory=dict)

    def add(self, key: str, value: float):
        if value:
            self.reasons[key] = round(value, 3)
            self.score += value


@dataclass
class RetrievalResult:
    tables: list[str]
    candidates: list[Candidate]
    metric_hits: list[dict] = field(default_factory=list)
    value_hits: dict[str, list[str]] = field(default_factory=dict)

    def debug(self) -> dict:
        return {
            "tables": self.tables,
            "scores": [
                {"table": c.table, "score": round(c.score, 3), "reasons": c.reasons}
                for c in self.candidates[:8]
            ],
            "metrics": [m["name"] for m in self.metric_hits],
            "value_hits": self.value_hits,
        }


class SchemaRetriever:
    def __init__(self, registry: Registry | None = None, top_k: int = 5):
        self.reg = registry or get_registry()
        self.top_k = top_k
        self._docs: list[str] = []
        self._names: list[str] = []
        self._bm25: BM25Okapi | None = None
        self._value_index = self.reg.all_value_index()
        self._col_alias = self._build_col_alias()
        self._build()

    # ---------------- 索引 ----------------
    def _doc_text(self, spec: TableSpec) -> str:
        parts = [spec.cn, " ".join(spec.aliases), spec.desc, spec.grain]
        for c in spec.columns:
            cn = spec.columns_note.get(c["name"]) or c.get("cn") or ""
            parts.append(f"{c['name'].replace('_', ' ')} {cn}")
        for m in spec.metrics:
            parts.append(m["name"])
        parts.extend(spec.sample_q)
        return " ".join(parts)

    def _build(self):
        for spec in self.reg.tables.values():
            self._names.append(spec.name)
            self._docs.append(self._doc_text(spec))
        self._bm25 = BM25Okapi([tokenize(d) for d in self._docs])

    def _build_col_alias(self) -> dict[str, list[str]]:
        """列中文名/同义词 → 列名，用于列级命中。"""
        idx: dict[str, list[str]] = {}
        for spec in self.reg.tables.values():
            for c in spec.columns:
                cn = spec.columns_note.get(c["name"]) or c.get("cn") or ""
                for word in [cn, c["name"].replace("_", " ")]:
                    if word and len(word) >= 2:
                        idx.setdefault(word, []).append(c["name"])
        for col, words in (self.reg.synonyms.get("columns") or {}).items():
            for w in words:
                idx.setdefault(w, []).append(col)
        return idx

    # ---------------- 打分 ----------------
    def retrieve(self, question: str, intent_tables: list[str] | None = None) -> RetrievalResult:
        cands = {n: Candidate(n) for n in self._names}

        # ① BM25
        raw = self._bm25.get_scores(tokenize(question))
        top = float(np.max(raw)) or 1.0
        for name, s in zip(self._names, raw):
            cands[name].add("bm25", 0.45 * float(s) / top)

        # ② 列级命中
        q_lower = question.lower()
        hit_cols: set[str] = set()
        for word, cols in self._col_alias.items():
            if word in q_lower:
                hit_cols.update(cols)
        for spec in self.reg.tables.values():
            cols = set(spec.column_names()) & hit_cols
            if cols:
                # 命中列占该表列数越少，说明越"专属"，权重越高
                ratio = len(cols) / max(len(spec.columns), 1)
                cands[spec.name].add("column_hit", 0.25 * min(1.0, len(cols) / 3) * (1 - 0.5 * ratio))

        # ③ 值级命中：问句里出现了具体的仓库名/货主名/储位编码
        value_hits: dict[str, list[str]] = {}
        for value, tables in self._value_index.items():
            if len(value) >= 2 and value.lower() in q_lower:
                value_hits[value] = tables
                for t in tables:
                    cands[t].add("value_hit", 0.20)

        # ④ 指标命中
        metric_hits = []
        for m in self.reg.metrics:
            names = [m["name"]] + list(m.get("aliases") or [])
            if any(n in q_lower for n in names):
                metric_hits.append(m)
                for t in m.get("tables", []):
                    cands[t].add("metric_hit", 0.35)

        # ⑤ 意图给定的表（改写层/多步上下文）
        for t in intent_tables or []:
            if t in cands:
                cands[t].add("intent", 0.30)

        # ⑥ 空表/极小表降噪：IoT 空表不该被 BM25 顶上来
        for spec in self.reg.tables.values():
            if spec.row_count == 0:
                cands[spec.name].add("empty_penalty", -0.10)

        ranked = sorted(cands.values(), key=lambda c: -c.score)
        picked = [c.table for c in ranked[: self.top_k] if c.score > 0.05]

        # 补桥表：保证 join 能写通，并且问句点名的维度表一定在
        bridges = self.reg.bridge_tables(picked, question)
        for b in bridges:
            if b not in picked:
                picked.append(b)

        if not picked:  # 完全没命中时给核心表兜底，让模型至少能看库存/出库
            picked = ["wms_inventory", "wms_out_orders"]

        return RetrievalResult(
            tables=picked, candidates=ranked, metric_hits=metric_hits, value_hits=value_hits
        )


_retriever: SchemaRetriever | None = None


def get_retriever() -> SchemaRetriever:
    global _retriever
    if _retriever is None:
        _retriever = SchemaRetriever()
    return _retriever
