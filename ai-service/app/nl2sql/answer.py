"""回答生成：表格来自结果集，文字只做解释。

核心约束：**LLM 不负责报数字**。
数字由模板直接渲染结果集得到；LLM 写的句子如果能通过"数字可溯源"校验就保留，否则删掉。
这一条把"编造数字"的可能性从"提示词祈祷"变成"代码保证"。
"""

from __future__ import annotations

import re
from dataclasses import dataclass, field
from decimal import Decimal
from typing import Any

from app.db import QueryResult
from app.llm import chat_llm

_NUM = re.compile(r"-?\d+(?:\.\d+)?")


@dataclass
class Answer:
    text: str
    numbers_ok: bool = True
    dropped_sentences: list[str] = field(default_factory=list)


def _fmt_num(v: Any) -> str:
    if isinstance(v, bool):
        return "是" if v else "否"
    if isinstance(v, Decimal):
        v = float(v)
    if isinstance(v, float):
        if abs(v - round(v)) < 1e-9:
            return f"{int(round(v)):,}"
        return f"{v:,.4f}".rstrip("0").rstrip(".")
    if isinstance(v, int):
        return f"{v:,}"
    return str(v)


def _traceable_numbers(result: QueryResult) -> set[str]:
    """结果集里能对上的数字集合（含千分位与原始两种写法）。"""
    out: set[str] = set()
    for row in result.rows:
        for v in row.values():
            if isinstance(v, (int, float, Decimal)) and not isinstance(v, bool):
                s = _fmt_num(v)
                out.add(s)
                out.add(s.replace(",", ""))
                try:
                    out.add(f"{float(v):.2f}")
                    out.add(f"{float(v):.4f}".rstrip("0").rstrip("."))
                except Exception:
                    pass
    out.add(str(result.row_count))
    return out


def _column_of_single_value(result: QueryResult) -> tuple[str, str] | None:
    if result.row_count == 1 and result.columns:
        col = result.columns[0]
        return col, _fmt_num(result.rows[0].get(col))
    return None


def _deterministic_text(result: QueryResult, question: str) -> str | None:
    """结果很小的时候不需要模型：直接用人话把结果说出来，100% 不会编。"""
    if result.row_count == 0:
        return "没有查到符合条件的数据。"
    if result.row_count == 1:
        parts = []
        for c in result.columns:
            v = result.rows[0].get(c)
            if v is None:
                continue
            parts.append(f"{c} {_fmt_num(v)}")
        if parts:
            return "；".join(parts) + "。"
    if len(result.columns) == 2 and result.row_count <= 3:
        col_x, col_y = result.columns
        seg = [f"{r.get(col_x)}：{_fmt_num(r.get(col_y))}" for r in result.rows]
        return "，".join(seg) + "。"
    return None


def synthesize(
    question: str,
    result: QueryResult,
    explanation: str = "",
    metric_notes: list[str] | None = None,
    use_llm: bool = True,
) -> Answer:
    base = _deterministic_text(result, question)
    if base is None and use_llm and result.row_count > 0:
        base = _llm_summary(question, result)

    if base is None:
        base = f"共查到 {result.row_count} 行结果，详见下表。"

    notes = list(metric_notes or [])
    text = base
    if explanation and explanation not in text:
        text = f"{text}{explanation if explanation.endswith('。') else explanation + '。'}"
    if notes:
        text += "（口径：" + "；".join(notes) + "）"
    return Answer(text=text)


def _llm_summary(question: str, result: QueryResult) -> str | None:
    """让模型只做"概括"，不做"补数"。返回的句子要逐句过数字校验。"""
    sample = result.rows[:20]
    cols = result.columns
    rows_txt = "\n".join(
        " | ".join(f"{_fmt_num(r.get(c))}" for c in cols) for r in sample
    )
    prompt = f"""下面是数据库真实查询结果（列：{'、'.join(cols)}；共 {result.row_count} 行，这里显示前 {len(sample)} 行）：

{rows_txt}

请用 1-2 句中文概括这个结果说明了什么。要求：
1. 只能用上面出现的数字，不要自己算新的数字（不要求和、不要算百分比，除非结果里已经有）；
2. 不要复述每一行，只说趋势、极值、异常；
3. 如果结果很规整，就说清最关键的一两个值。"""
    try:
        r = chat_llm().complete(
            system="你是仓储运营数据分析助手，只做客观概括，绝不编造数字。",
            user=prompt,
            temperature=0.2,
            max_tokens=200,
        )
    except Exception:
        return None

    allowed = _traceable_numbers(result)
    kept, dropped = [], []
    for sent in re.split(r"(?<=[。！？])", r.text.strip()):
        if not sent.strip():
            continue
        nums = [n for n in _NUM.findall(sent)]
        if nums and not all(n.replace(",", "") in allowed for n in nums):
            dropped.append(sent.strip())
            continue
        kept.append(sent.strip())
    if not kept:
        return f"共查到 {result.row_count} 行结果，详见下表。"
    return "".join(kept)
