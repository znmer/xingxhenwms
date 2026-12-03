"""用户反馈落盘：赞/踩 + 归因标签，作为评测集的候选来源。

为什么要做这个而不是只看离线评测：离线集是我们自己想的题，
真实用户问法才是分布。踩的数据攒够一批就人工过一遍，补进 eval/dataset.jsonl。
"""

from __future__ import annotations

import json
import time
from pathlib import Path

from app.config import BASE_DIR

FEEDBACK_PATH = BASE_DIR / "data" / "feedback.jsonl"


def save_feedback(payload: dict) -> None:
    FEEDBACK_PATH.parent.mkdir(parents=True, exist_ok=True)
    record = {"ts": time.time(), **payload}
    with FEEDBACK_PATH.open("a", encoding="utf-8") as f:
        f.write(json.dumps(record, ensure_ascii=False) + "\n")


def load_feedback(limit: int = 200) -> list[dict]:
    if not FEEDBACK_PATH.exists():
        return []
    lines = FEEDBACK_PATH.read_text(encoding="utf-8").splitlines()[-limit:]
    return [json.loads(x) for x in lines if x.strip()]
