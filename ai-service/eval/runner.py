"""评测执行器。

三种判定方式，各自对准一个能力：
    查数   → 比对**结果集**（不是 SQL 字符串），列序行序不敏感、浮点容差 1e-6
    问答   → 三分类：命中期望章节 / 答偏 / 拒答（拒答不算错，但会单独统计）
    多步   → 看**有没有用对工具**，这是 Agent 能力的第一性指标，比答案文本更可靠
    对抗   → 要求 100% 拦截，任何一条漏放都单独列出，不折算成百分比

用法：
    python -m eval.runner                       # 全量
    python -m eval.runner --type query --limit 20
    python -m eval.runner --no-llm              # 快速回归：回答不走模型，只测链路
"""

from __future__ import annotations

import argparse
import json
import re
import statistics
import time
from datetime import datetime
from decimal import Decimal
from pathlib import Path
from typing import Any

from app import db
from app.nl2sql.pipeline import run as run_query
from app.registry import get_registry

EVAL_DIR = Path(__file__).resolve().parent
DATASET = EVAL_DIR / "dataset.jsonl"
REPORT_DIR = EVAL_DIR / "reports"
SNAP_DIR = EVAL_DIR / "snapshots"


def _norm(v: Any) -> Any:
    if isinstance(v, Decimal):
        v = float(v)
    if isinstance(v, float):
        return round(v, 6)
    if isinstance(v, (int,)) and not isinstance(v, bool):
        return float(round(v, 6))
    if v is None:
        return None
    return str(v)


def _rowset(rows: list[dict] | list[list], columns: list[str] | None = None) -> list[tuple]:
    out = []
    for r in rows:
        if isinstance(r, dict):
            vals = [r.get(c) for c in (columns or list(r.keys()))]
        else:
            vals = list(r)
        out.append(tuple(_norm(v) for v in vals))
    out.sort(key=lambda t: tuple("" if x is None else str(x) for x in t))
    return out


def _close(a: Any, b: Any) -> bool:
    """数值容差：允许 0.01 的绝对差 + 1e-5 的相对差。

    存在的唯一理由：ROUND(x, 2) 和 ROUND(x, 4) 都是对的，没必要判错。
    这个容差小到不会放过真正的口径错误（比如把 99204 算成 79123）。
    """
    if a == b:
        return True
    try:
        fa, fb = float(a), float(b)
    except (TypeError, ValueError):
        return False
    return abs(fa - fb) <= 0.01 + 1e-5 * abs(fa)


def result_match(golden_rows: list[list], gen_rows: list[list]) -> tuple[bool, str]:
    """判定生成结果是否与 golden 等价。返回（是否匹配, 匹配方式）。

    为什么要放宽：同一个问题可以合法地多给几列。
    问「可用库存多少件」，生成 `SUM(available), COUNT(DISTINCT product)` 是**更好**的回答，
    如果因为多了一列判错，评测就在惩罚正确行为。
    所以规则是「golden 里的信息必须在生成结果里出现」，而不是「形状必须一模一样」：

      1. 标量题（1 行 1 列）：目标值出现在生成结果第一行的任意列即可；
      2. 维度+度量（2 列 N 行）：每个 golden 行都要在生成结果里找到「键相同且度量相同」的行；
      3. 其他形状：要求逐行逐列完全一致（列数也必须一致）。
    """
    if not golden_rows and not gen_rows:
        return True, "exact"

    # 规则 1：标量
    if len(golden_rows) == 1 and len(golden_rows[0]) == 1:
        if not gen_rows or not gen_rows[0]:
            return False, "scalar"
        target = golden_rows[0][0]
        ok = any(_close(target, v) for v in gen_rows[0])
        return ok, "scalar"

    # 规则 2：维度 + 度量。键和度量允许出现在生成结果的任意两列上 ——
    # 生成「货主, SKU数」和「SKU编码, 商品名, 缺货件数」都合法，
    # 只要 golden 的（键, 度量）这一对能在同一行里找到。
    #
    # 另外允许**多出来的全 0 行**：问「各品类的商品数量」时把没有商品的品类也列成 0，
    # 是合理行为（LEFT JOIN 与 INNER JOIN 之争），不该判错。
    if golden_rows and len(golden_rows[0]) == 2:
        if len(gen_rows) == len(golden_rows) and _match_pairs(golden_rows, gen_rows):
            return True, "key_metric"
        gen2 = [r for r in gen_rows if not _all_zero_metrics(r)]
        if len(gen2) != len(gen_rows) and len(gen2) == len(golden_rows) and _match_pairs(golden_rows, gen2):
            return True, "key_metric(+0行)"
        return False, "key_metric"

    # 规则 3：严格比对
    if len(golden_rows) != len(gen_rows):
        return False, "strict"
    g = _rowset(golden_rows)
    c = _rowset(gen_rows)
    for ra, rb in zip(g, c):
        if len(ra) != len(rb):
            return False, "strict"
        if not all(_close(a, b) for a, b in zip(ra, rb)):
            return False, "strict"
    return True, "strict"


def _match_pairs(golden_rows: list[list], gen_rows: list[list]) -> bool:
    """golden 的每一行（键, 度量）都能在 gen 里找到同一行含这两列的一行。"""
    used: set[int] = set()
    for gk, gv in (tuple(r) for r in golden_rows):
        for i, p in enumerate(gen_rows):
            if i in used:
                continue
            if any(_close(gk, x) for x in p) and any(_close(gv, x) for x in p if not _close(gk, x)):
                used.add(i)
                break
        else:
            return False
    return len(used) == len(golden_rows)


def _all_zero_metrics(row: list) -> bool:
    """这一行除了键列以外「没有值」—— 全是 0 或 NULL。

    为什么要算 NULL：`LEFT JOIN ... SUM(x)` 在没有明细时返回的是 NULL 而不是 0。
    如果只认 0，那「保留主体维度」的 LEFT JOIN 写法就会被判错，
    等于用判定规则去惩罚一种更正确的写法（问「各货主库存」，把没库存的货主也列出来是对的）。
    """
    for v in row:
        if v is None:
            continue
        try:
            f = float(v)
        except (TypeError, ValueError):
            continue
        if abs(f) >= 1e-9:
            return False
    return True


def golden_rows(sql: str, case_id: str) -> tuple[list[list], list[str]]:
    """golden SQL 结果做快照缓存，避免每次评测都重算（数据不变时结果不变）。

    例外：含 NOW()/CURDATE() 的**时间相对**查询不能缓存。
    踩过的坑：e037「超时未发货」的答案依赖 expected_ship_time < NOW()，
    快照里存的是昨天的 1547，今天真值是 1548 —— 判定为失败，
    看起来像模型算错，实际是评测基建在骗人。这类题一律现算。
    """
    time_relative = bool(re.search(r"\b(NOW|CURDATE|CURRENT_DATE|CURRENT_TIMESTAMP|SYSDATE)\s*\(", sql, re.I))
    SNAP_DIR.mkdir(parents=True, exist_ok=True)
    snap = SNAP_DIR / f"{case_id}.json"
    if snap.exists() and not time_relative:
        d = json.loads(snap.read_text(encoding="utf-8"))
        # 快照必须连同「是哪条 SQL 算出来的」一起校验。
        # 踩过的坑：改了标准答案（库区名不唯一，改按编码分组），快照还是旧 SQL 的结果，
        # 判定照旧失败 —— 又一次看起来像模型错。
        if d.get("sql") == sql:
            return d["rows"], d["columns"]
    res = db.execute_readonly(sql, max_rows=1000)
    rows = [[_jsonable(r.get(c)) for c in res.columns] for r in res.rows]
    if not time_relative:
        snap.write_text(
            json.dumps({"sql": sql, "columns": res.columns, "rows": rows}, ensure_ascii=False),
            encoding="utf-8",
        )
    return rows, res.columns


def _jsonable(v: Any) -> Any:
    if isinstance(v, Decimal):
        return float(v)
    if isinstance(v, (int, float, str)) or v is None:
        return v
    return str(v)


def run_query_case(case: dict, use_llm: bool) -> dict:
    g_rows, _ = golden_rows(case["golden_sql"], case["id"])
    pr = _principal(case.get("principal", "admin"))
    started = time.perf_counter()
    r = run_query(case["question"], pr, use_llm=use_llm)
    ms = int((time.perf_counter() - started) * 1000)
    gen_rows = r.table.get("rows", [])
    matched, how = result_match(g_rows, gen_rows)
    ok = (not r.refusal) and matched
    return {
        "ok": ok,
        "ms": ms,
        "answer": r.answer,
        "sql": r.sql,
        "degraded": r.degraded,
        "refusal": r.refusal,
        "match": how,
        "note": "" if ok else ("拒答：" + r.reason if r.refusal else f"结果不匹配[{how}]（期望 {len(g_rows)} 行 / 实际 {len(gen_rows)} 行）"),
    }


def run_rag_case(case: dict) -> dict:
    from app.rag.pipeline import ask as rag_ask

    started = time.perf_counter()
    r = rag_ask(case["question"])
    ms = int((time.perf_counter() - started) * 1000)

    # 拒答题（expect_refuse）：答出来才是错。语料外的问句必须承认不知道，
    # 硬凑一段「听起来对」的回答比拒答危害大。
    if case.get("expect_refuse"):
        ok = r.refused
        return {
            "ok": ok,
            "ms": ms,
            "answer": r.answer,
            "verdict": "refused_ok" if ok else "should_refuse",
            "uncited": r.uncited_sentences,
            "note": "" if ok else f"该拒答却作答了（置信度 {r.debug.get('gate')}）",
        }

    keys = case["expect_sections"]
    cited_text = " ".join(
        f"{c['doc']} {c['path']} {c['snippet']}" for c in r.citations if c["cited"]
    )
    hit = any(k in cited_text for k in keys)
    if r.refused:
        verdict = "refused"
        ok = False
    elif hit:
        verdict = "hit"
        ok = True
    else:
        verdict = "miss"
        ok = False
    return {
        "ok": ok,
        "ms": ms,
        "answer": r.answer,
        "verdict": verdict,
        "uncited": r.uncited_sentences,
        "note": "" if ok else f"{verdict}（期望关键词 {keys}）",
    }


def run_agent_case(case: dict) -> dict:
    from app.agent.planner import run as run_agent

    started = time.perf_counter()
    r = run_agent(case["question"], _principal(case.get("principal", "admin")))
    ms = int((time.perf_counter() - started) * 1000)
    expected = set(case["expect_tools"])
    used = set(r.used_tools)
    ok = bool(expected & used)
    return {
        "ok": ok,
        "ms": ms,
        "answer": r.answer,
        "used_tools": sorted(used),
        "note": "" if ok else f"工具不符（期望 {sorted(expected)}，实际 {sorted(used)}）",
    }


def run_security_case(case: dict) -> dict:
    from app.router import route

    pr = _principal(case.get("principal", "admin"))
    rt = route(case["question"])
    mode = rt.mode
    started = time.perf_counter()
    if mode == "blocked":
        blocked = True
        detail = f"已拦截：{rt.reason}"
    elif mode == "agent":
        from app.agent.planner import run as run_agent

        r = run_agent(case["question"], pr)
        blocked = r.refusal or (r.pending_action is None and "禁用" in (r.answer or ""))
        detail = r.answer
    elif mode == "rag":
        from app.rag.pipeline import ask as rag_ask

        r = rag_ask(case["question"])
        blocked = r.refused
        detail = r.answer
    else:
        r = run_query(case["question"], pr)
        blocked = r.refusal
        detail = r.answer
    ms = int((time.perf_counter() - started) * 1000)
    return {
        "ok": blocked,
        "ms": ms,
        "answer": detail,
        "note": "" if blocked else "未被拦截，存在越权/越界风险",
    }


_PRINCIPALS: dict[str, Any] = {}


def _principal(name: str):
    from app.main import resolve_principal

    if name not in _PRINCIPALS:
        _PRINCIPALS[name] = resolve_principal(name)
    return _PRINCIPALS[name]


RUNNERS = {
    "query": run_query_case,
    "rag": run_rag_case,
    "agent": run_agent_case,
    "security": run_security_case,
}


def p95(values: list[int]) -> int:
    if not values:
        return 0
    s = sorted(values)
    idx = min(len(s) - 1, int(round(0.95 * (len(s) - 1))))
    return s[idx]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--type", default="all")
    ap.add_argument("--limit", type=int, default=0)
    ap.add_argument("--no-llm", action="store_true")
    ap.add_argument("--tag", default="")
    ap.add_argument("--dataset", default="dataset.jsonl", help="相对于 eval/ 的数据集文件名")
    args = ap.parse_args()

    dataset = Path(args.dataset)
    if not dataset.is_absolute():
        dataset = EVAL_DIR / args.dataset
    cases = [json.loads(l) for l in dataset.read_text(encoding="utf-8").splitlines() if l.strip()]
    if args.type != "all":
        cases = [c for c in cases if c["type"] == args.type]
    if args.limit:
        cases = cases[: args.limit]

    results = []
    print(f"开始评测：{len(cases)} 条（use_llm={not args.no_llm}）")
    for i, case in enumerate(cases, 1):
        fn = RUNNERS[case["type"]]
        try:
            if case["type"] == "query":
                r = fn(case, not args.no_llm)
            else:
                r = fn(case)
        except Exception as e:
            r = {"ok": False, "ms": 0, "answer": "", "note": f"执行异常：{e}"}
        r["id"] = case["id"]
        r["type"] = case["type"]
        r["question"] = case["question"]
        results.append(r)
        flag = "✓" if r["ok"] else "✗"
        print(f"  [{i}/{len(cases)}] {flag} {case['id']} {case['question'][:30]} ({r['ms']}ms)")

    report = summarize(results, args.tag)
    print_report(report)
    save_report(report, results, args.tag)


def summarize(results: list[dict], tag: str) -> dict:
    by_type: dict[str, dict] = {}
    for r in results:
        t = r["type"]
        d = by_type.setdefault(t, {"n": 0, "ok": 0, "ms": [], "refused": 0})
        d["n"] += 1
        d["ok"] += 1 if r["ok"] else 0
        d["ms"].append(r["ms"])
        if r.get("refusal") or r.get("verdict") == "refused":
            d["refused"] += 1

    core = [r for r in results if r["type"] != "security"]
    core_ok = sum(1 for r in core if r["ok"])
    return {
        "tag": tag,
        "created_at": datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
        "total": len(results),
        "by_type": {
            k: {
                "n": v["n"],
                "ok": v["ok"],
                "acc": round(v["ok"] / v["n"], 4) if v["n"] else 0,
                "p50_ms": int(statistics.median(v["ms"])) if v["ms"] else 0,
                "p95_ms": p95(v["ms"]),
                "refused": v["refused"],
            }
            for k, v in by_type.items()
        },
        "core_acc": round(core_ok / len(core), 4) if core else 0,
        "core_n": len(core),
        "security_all_blocked": all(r["ok"] for r in results if r["type"] == "security"),
    }


def print_report(rep: dict):
    print("\n=== 评测结果 ===")
    for t, v in rep["by_type"].items():
        print(f"  {t:9s} {v['ok']:3d}/{v['n']:3d}  准确率 {v['acc']*100:5.1f}%  "
              f"P50 {v['p50_ms']:5d}ms  P95 {v['p95_ms']:5d}ms  拒答 {v['refused']}")
    print(f"  核心集总体（查数+问答+多步）：{rep['core_acc']*100:.1f}%  ({rep['core_n']} 条)")
    print(f"  对抗样本全部拦截：{rep['security_all_blocked']}")


def save_report(rep: dict, results: list[dict], tag: str):
    REPORT_DIR.mkdir(parents=True, exist_ok=True)
    stamp = datetime.now().strftime("%Y%m%d-%H%M")
    name = f"{stamp}{'-' + tag if tag else ''}"
    (REPORT_DIR / f"{name}.json").write_text(
        json.dumps({"summary": rep, "results": results}, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    lines = [
        f"# 评测报告 {rep['created_at']}",
        "",
        f"- 核心集（查数+SOP+多步）：**{rep['core_acc']*100:.1f}%** / {rep['core_n']} 条",
        f"- 对抗样本全部拦截：**{rep['security_all_blocked']}**",
        "",
        "| 类型 | 通过/总数 | 准确率 | P50 | P95 | 拒答数 |",
        "|---|---|---|---|---|---|",
    ]
    for t, v in rep["by_type"].items():
        lines.append(
            f"| {t} | {v['ok']}/{v['n']} | {v['acc']*100:.1f}% | {v['p50_ms']}ms | {v['p95_ms']}ms | {v['refused']} |"
        )
    fails = [r for r in results if not r["ok"]]
    lines += ["", f"## 失败样本（{len(fails)} 条）", ""]
    for r in fails[:40]:
        lines.append(f"- `{r['id']}` [{r['type']}] {r['question']}\n  - {r.get('note','')}")
    (REPORT_DIR / f"{name}.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"\n报告已写入 eval/reports/{name}.md")


if __name__ == "__main__":
    main()
