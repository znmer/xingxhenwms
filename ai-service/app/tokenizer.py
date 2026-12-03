"""统一分词器：给 jieba 装上仓储领域词典。

为什么必须这么做（实测踩到的坑）：
    jieba 默认会把「在库」切成「在」+「库」两个单字，而单字会被长度过滤掉，
    结果「在库总件数是多少」这句话里，「在库」这个关键信息直接消失了，
    BM25 完全命中不到 wms_inventory —— 检索失败不是打分的问题，是分词把词吃掉了。

做法：启动时把语义层里的所有表别名、指标别名、列同义词都加进 jieba 词典。
这样「在库」「可用库存」「短拣」「波次策略」这类词都能作为整体被切出来。
"""

from __future__ import annotations

import re
import threading

import jieba

jieba.setLogLevel(60)

_ASCII = re.compile(r"[a-zA-Z_][a-zA-Z0-9_]{1,}")
_CN = re.compile(r"[\u4e00-\u9fa5]+")

# 兜底域词表：即使语义层没写全，这些词也必须整体切出来
BASE_WORDS = [
    "在库", "可用", "已分配", "可售", "不良品", "临期", "效期", "批次", "储位",
    "货位", "库位", "库区", "巷道", "波次", "组波", "拣货", "拣选", "上架",
    "收货", "出库", "入库", "缺货", "短拣", "短收", "超收", "破损", "分配失败",
    "及时率", "周转天数", "库容", "利用率", "作业员", "承运商", "包材", "告警",
    "任务", "单据", "明细", "货主", "仓库", "件数", "单量", "占比", "排名",
    "履约", "补货", "盘点", "流水", "对账", "实物", "锁定", "预占",
    # 2026-12-02 补：这几条是测评里真的漏召过、或一个字之差就切错的
    "三段量", "事务类型", "状态机", "拣货路径", "完成率", "准时发货",
    "沉默周期", "连续周期", "可售储位", "不可售", "移库", "调整单",
]

_loaded = False
_lock = threading.Lock()


def _load_vocab():
    global _loaded
    if _loaded:
        return
    with _lock:
        if _loaded:
            return
        for w in BASE_WORDS:
            jieba.add_word(w, freq=20000)
        try:
            from app.registry import get_registry

            reg = get_registry()
            words: set[str] = set()
            for spec in reg.tables.values():
                words.add(spec.cn)
                words.update(spec.aliases)
            for lst in (reg.synonyms.get("tables") or {}).values():
                words.update(lst)
            for lst in (reg.synonyms.get("columns") or {}).values():
                words.update(lst)
            for m in reg.metrics:
                words.add(m["name"])
                words.update(m.get("aliases") or [])
            for w in words:
                if w and len(w) >= 2 and _CN.search(w):
                    jieba.add_word(w, freq=20000)
        except Exception:
            pass
        _loaded = True


def tokenize(text: str, min_len: int = 2) -> list[str]:
    _load_vocab()
    text = text.lower()
    tokens = _ASCII.findall(text)
    for seg in _CN.findall(text):
        for t in jieba.cut(seg):
            t = t.strip()
            if not t:
                continue
            if len(t) >= min_len or t in ("仓", "单", "件", "货"):
                tokens.append(t)
    return tokens
