"""SOP 问答：只依据检索到的原文回答，每条结论必须带出处。

这层的核心不是"答得好"，而是"答不住就拒"：
  - 检索为空 / rerank 分数低于阈值 → 直接拒答，给出最接近的章节让人自己看
  - 回答里的每个数字都要能在被引用的原文块里找到，找不到就标为"无出处"
  - 引用编号必须真实存在（防止模型编 [7] 这种不存在的来源）
"""

from __future__ import annotations

import re
from dataclasses import dataclass, field

from app.config import settings
from app.llm import chat_llm
from app.rag.store import Hit, get_kb

_CITE = re.compile(r"\[(\d{1,2})\]")
_NUM = re.compile(r"\d+(?:\.\d+)?")

SYSTEM = """你是星宸 WMS 的运营支持助手，依据给定的《操作手册/SOP》片段回答仓内作业问题。

规则：
1. 只能依据给定资料回答，不要引入资料之外的经验或常识。
2. 每个结论后面必须标出处编号，格式 [1]、[2]，编号对应资料块。
3. 如果资料里没有直接答案，明确说"手册中没有这条规定"，并指出最接近的章节名，不要编。
4. 涉及数量、时限、状态名的地方要原样引用资料里的说法。
5. 回答控制在 5 句以内，先给结论，再给依据。"""


@dataclass
class RagAnswer:
    answer: str
    citations: list[dict] = field(default_factory=list)
    refused: bool = False
    reason: str = ""
    uncited_sentences: list[str] = field(default_factory=list)
    debug: dict = field(default_factory=dict)

    def to_dict(self) -> dict:
        return {
            "answer": self.answer,
            "citations": self.citations,
            "refused": self.refused,
            "reason": self.reason,
            "uncited_sentences": self.uncited_sentences,
            "debug": self.debug,
        }


def _lex_overlap(question: str, text: str) -> float:
    """问题与原文的内容词重合度。用来判断"分数低但确实相关"的情况。

    为什么要两个信号：rerank 分数对口语化提问偏低（术语不重合），
    但字面又能对上几个关键词，这种应该放行；而完全无关的问题两者都低。
    """
    from app.rag.store import tokenize_cn

    q = {t for t in tokenize_cn(question) if len(t) >= 2}
    d = {t for t in tokenize_cn(text) if len(t) >= 2}
    if not q or not d:
        return 0.0
    return len(q & d) / len(q)


def _context(hits: list[Hit]) -> str:
    blocks = []
    for i, h in enumerate(hits, 1):
        blocks.append(f"[{i}] 《{h.chunk.doc}》{h.chunk.path}\n{h.chunk.text}")
    return "\n\n".join(blocks)


def _citations(hits: list[Hit], used: set[int]) -> list[dict]:
    out = []
    for i, h in enumerate(hits, 1):
        out.append(
            {
                "index": i,
                "doc": h.chunk.doc,
                "section": h.chunk.section,
                "path": h.chunk.path,
                "cited": i in used,
                # 对外展示用余弦（0~1 可解释）；rerank 原始分只进 debug，
                # 因为不同供应商量纲不同（logits vs 概率），摆给用户看会误导
                "score": round(h.vec_sim, 4),
                "rerank": None if h.rerank_score is None else round(h.rerank_score, 4),
                "snippet": h.chunk.text[:160],
            }
        )
    return out


def _verify(text: str, hits: list[Hit]) -> tuple[list[str], bool]:
    """返回（无出处句子, 是否引用了不存在的编号）。"""
    cited_idx = {int(x) for x in _CITE.findall(text)}
    bad_ref = any(i < 1 or i > len(hits) for i in cited_idx)
    cited_text = " ".join(hits[i - 1].chunk.text for i in cited_idx if 1 <= i <= len(hits))
    uncited = []
    for sent in re.split(r"(?<=[。！？\n])", text):
        s = sent.strip()
        if not s:
            continue
        nums = _NUM.findall(s)
        if not nums:
            continue
        src = cited_text if cited_text else " ".join(h.chunk.text for h in hits)
        if not all(n in src for n in nums):
            uncited.append(s)
    return uncited, bad_ref


def ask(question: str, top_k: int = 5, use_llm: bool = True) -> RagAnswer:
    kb = get_kb()
    hits = kb.search(question, k=top_k)
    if not hits:
        return RagAnswer(
            answer="知识库还没有建索引，先运行 `python -m app.rag.indexer` 建索引。",
            refused=True,
            reason="index_empty",
        )

    # 门控：先看重排（最准），但不同供应商量纲不同，必须分档处理：
    #   概率型（0~1）  → 直接比 0.35
    #   logits 型      → 比标定阈值 16.5（实测域内最低 17.0、域外最高 15.9）
    #   重排不可用      → 退回嵌入余弦 0.55
    # 字面重合永远作为第二信号兜底：口语化提问术语不重合，余弦也偏低，但确实相关。
    best_vec = max(h.vec_sim for h in hits)
    top_hit = max(hits, key=lambda h: h.vec_sim)
    lex = _lex_overlap(question, top_hit.chunk.text)
    raws = [h.rerank_score for h in hits if h.rerank_score is not None]
    best_raw = max(raws) if raws else None

    if best_raw is None:
        signal = "vec"
        confident = best_vec >= settings.rag_vec_min
        plausible = best_vec >= settings.rag_vec_low and lex >= 0.2
    elif best_raw <= 1.0:
        signal = "rerank_prob"
        confident = best_raw >= settings.rag_min_score
        plausible = best_raw >= settings.rag_min_score * 0.6 and lex >= 0.25
    else:
        signal = "rerank_logit"
        confident = best_raw >= settings.rerank_min_logit
        plausible = best_raw >= settings.rerank_min_logit - 3.5 and lex >= 0.35

    debug = {
        "hits": [
            {
                "doc": h.chunk.doc,
                "path": h.chunk.path,
                "vec": round(h.vec_sim, 4),
                "rerank": None if h.rerank_score is None else round(h.rerank_score, 4),
                "source": h.source,
            }
            for h in hits
        ],
        "gate": signal,
        "best_vec": round(best_vec, 4),
        "best_rerank": None if best_raw is None else round(best_raw, 4),
        "lex_overlap": round(lex, 4),
    }

    if not (confident or plausible):
        near = "、".join(f"《{h.chunk.doc}》{h.chunk.section}" for h in hits[:2])
        return RagAnswer(
            answer=(
                "手册里没有找到能直接回答这个问题的内容，我不做推测。\n"
                f"最接近的章节是：{near}。建议直接看这两节，或联系仓库主管确认。"
            ),
            refused=True,
            reason="low_score",
            citations=_citations(hits, set()),
            debug=debug,
        )

    if not use_llm:
        top = hits[0]
        return RagAnswer(
            answer=f"《{top.chunk.doc}》{top.chunk.path}：{top.chunk.text[:200]}… [1]",
            citations=_citations(hits, {1}),
            debug=debug,
        )

    try:
        res = chat_llm().complete(
            SYSTEM,
            f"资料：\n{_context(hits)}\n\n问题：{question}",
            temperature=0.1,
            max_tokens=600,
        )
        text = res.text.strip()
        debug["latency_ms"] = res.latency_ms
        debug["usage"] = res.usage
    except Exception as e:
        top = hits[0]
        return RagAnswer(
            answer=f"（模型不可用，先给出手册原文）《{top.chunk.doc}》{top.chunk.path}：{top.chunk.text[:200]}…",
            citations=_citations(hits, {1}),
            reason=str(e),
            debug=debug,
        )

    used = {int(x) for x in _CITE.findall(text)}
    uncited, bad_ref = _verify(text, hits)
    debug["cited_indexes"] = sorted(used)
    debug["bad_reference"] = bad_ref

    if not used:
        text = "（下面这段没有引用到原文，请谨慎参考）\n" + text
    if bad_ref:
        text += "\n\n（注：回答中出现了不存在的出处编号，已标出，请以引用的原文为准。）"

    return RagAnswer(
        answer=text,
        citations=_citations(hits, used),
        uncited_sentences=uncited,
        debug=debug,
    )
