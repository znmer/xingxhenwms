"""能力边界与话题守卫。

两类拒绝：
  1. 系统里根本没有的数据（金额、工时）—— 直接说清原因并给替代方案；
  2. 与仓储无关的问题 —— 不让模型硬凑一个 SQL 出来。

拒答做得准，比多答对一道题更能体现工程能力：乱答是负分，拒答是零分，答对才是正分。
"""

from __future__ import annotations

from dataclasses import dataclass, field

from app.registry import Registry, get_registry


@dataclass
class GuardResult:
    blocked: bool = False
    reason: str = ""
    suggest: str = ""
    topic: str = ""
    matched: list[str] = field(default_factory=list)


def _domain_vocabulary(reg: Registry) -> set[str]:
    words: set[str] = set()
    for spec in reg.tables.values():
        words.add(spec.cn)
        words.update(spec.aliases)
    for words_list in (reg.synonyms.get("synonyms", {}).get("tables") or {}).values():
        words.update(words_list)
    for m in reg.metrics:
        words.add(m["name"])
        words.update(m.get("aliases") or [])
    # 作业动作/状态词（破损、实收、上架…）：不在表名列名里，只写在 desc 里，
    # 不显式补进来就会把「破损件数占实收件数的比例」误判成域外问题。
    words.update(reg.synonyms.get("guard_terms") or [])
    words.update({"统计", "多少", "几个", "排名", "占比", "趋势", "对比", "列表"})
    return {w for w in words if len(w) >= 2}


def check(question: str, reg: Registry | None = None) -> GuardResult:
    reg = reg or get_registry()
    q = question.lower()

    for item in reg.unsupported:
        hits = [p for p in item.get("patterns", []) if p.lower() in q]
        if hits:
            return GuardResult(
                blocked=True,
                reason=item["reason"],
                suggest=item.get("suggest", ""),
                topic=item.get("topic", ""),
                matched=hits,
            )

    vocab = _domain_vocabulary(reg)
    hit = sorted({w for w in vocab if w.lower() in q}, key=len, reverse=True)
    if not hit:
        return GuardResult(
            blocked=True,
            reason="这个问题看起来和仓储数据无关，我不确定要查哪张表。",
            suggest="可以试着问：库存有多少、本周发货单量、哪些波次还没拣完、缺货最多的 SKU 等。",
            topic="out_of_scope",
        )
    return GuardResult(blocked=False, matched=hit[:8])
