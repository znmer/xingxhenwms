"""Markdown 切分：按标题层级切，表格整块保留。

为什么不用固定长度滑窗：
  SOP 的语义单元是「小节」——「异常现象 / 判定条件 / 处理动作」必须在一起，
  滑窗切一半，召回后模型看到的是半张表，答案必然错。
所以：先按标题切，超长的再按段落二次切，表格永远不切。
"""

from __future__ import annotations

import re
from dataclasses import dataclass
from pathlib import Path

MAX_CHARS = 600
MIN_CHARS = 80

_HEADING = re.compile(r"^(#{1,4})\s+(.*)$")


@dataclass
class Chunk:
    doc: str
    section: str
    path: str
    text: str
    order: int

    @property
    def cid(self) -> str:
        return f"{self.doc}#{self.order}"

    def citation(self) -> str:
        return f"{self.doc} · {self.path}"


def _is_table_line(line: str) -> bool:
    s = line.strip()
    return s.startswith("|")


def _split_long(text: str, limit: int = MAX_CHARS) -> list[str]:
    """超长小节按段落切；段落里带表格的整块走，不再细分。"""
    if len(text) <= limit:
        return [text]
    paras: list[str] = []
    buf: list[str] = []
    in_table = False
    for line in text.splitlines():
        if _is_table_line(line):
            in_table = True
            buf.append(line)
            continue
        if in_table and not _is_table_line(line) and line.strip():
            in_table = False
        if not line.strip() and not in_table:
            if buf:
                paras.append("\n".join(buf).strip())
                buf = []
            continue
        buf.append(line)
    if buf:
        paras.append("\n".join(buf).strip())

    out, cur = [], ""
    for p in paras:
        if len(cur) + len(p) + 2 <= limit:
            cur = f"{cur}\n\n{p}".strip()
        else:
            if cur:
                out.append(cur)
            cur = p
    if cur:
        out.append(cur)
    return out or [text]


def split_markdown(path: Path) -> list[Chunk]:
    raw = path.read_text(encoding="utf-8")
    doc = path.stem
    chunks: list[Chunk] = []
    stack: list[tuple[int, str]] = []
    cur_title = "概述"
    cur_lines: list[str] = []
    order = 0

    def flush():
        nonlocal order, cur_lines
        body = "\n".join(cur_lines).strip()
        if len(body) < MIN_CHARS:
            cur_lines = []
            return
        # 路径去重：标题已在栈里时不再重复拼接（避免「A > B > B」）
        titles = [t for _, t in stack]
        if cur_title and (not titles or titles[-1] != cur_title):
            titles.append(cur_title)
        path_str = " > ".join(titles)
        for part in _split_long(body):
            if len(part) < 20:
                continue
            chunks.append(
                Chunk(doc=doc, section=cur_title, path=path_str, text=part, order=order)
            )
            order += 1
        cur_lines = []

    for line in raw.splitlines():
        m = _HEADING.match(line)
        if m:
            flush()
            level = len(m.group(1))
            title = m.group(2).strip()
            while stack and stack[-1][0] >= level:
                stack.pop()
            stack.append((level, title))
            cur_title = title
            continue
        cur_lines.append(line)
    flush()
    return chunks


def load_corpus(corpus_dir: Path) -> list[Chunk]:
    chunks: list[Chunk] = []
    for p in sorted(corpus_dir.rglob("*.md")):
        chunks.extend(split_markdown(p))
    return chunks
