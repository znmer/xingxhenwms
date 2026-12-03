"""建索引 CLI：python -m app.rag.indexer [--stats]

过程：读 corpus/**.md → 按标题切分 → 批量嵌入 → 写 pgvector → 重建内存 BM25。
幂等：每次全量重建（语料几百块，全量比增量简单可靠）。
"""

from __future__ import annotations

import argparse

from app.config import settings
from app.rag.splitter import load_corpus
from app.rag.store import get_kb


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--stats", action="store_true", help="只看索引现状，不重建")
    args = ap.parse_args()

    kb = get_kb()
    if args.stats:
        print(f"backend: {kb.describe()}")
        return

    chunks = load_corpus(settings.corpus_dir)
    if not chunks:
        print("corpus 为空，先写 SOP")
        return
    sizes = [len(c.text) for c in chunks]
    stats = kb.rebuild(chunks)
    print(f"后端: {stats['backend']}   文档: {stats['docs']}  切块: {stats['chunks']}")
    print(f"块长: min={min(sizes)} avg={sum(sizes)//len(sizes)} max={max(sizes)}")
    for c in chunks[:3]:
        print(f"  - {c.doc} | {c.path} | {len(c.text)} 字")


if __name__ == "__main__":
    main()
