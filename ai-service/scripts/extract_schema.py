"""从 MySQL 元数据抽取 schema，生成 registry/auto_schema.json 与 registry/dicts.yaml。

设计说明：
- 用管理员账号运行（离线构建步骤），运行时服务只用 ai_readonly 账号，且只读 wms_*。
- 列注释几乎 100% 覆盖（实测 609 列里仅 60 列无注释，且都是 id/tenant_id），所以列语义可以自动抽；
  但 28/32 张表没有表注释、全库只有 5 个外键，所以「表含义」和「join 关系」必须手写（见 tables.yaml / joins.yaml）。

用法：
    python scripts/extract_schema.py --user root --password 123456
"""

from __future__ import annotations

import argparse
import json
from collections import defaultdict
from pathlib import Path

import pymysql
from pymysql.cursors import DictCursor

ROOT = Path(__file__).resolve().parent.parent
OUT_JSON = ROOT / "registry" / "auto_schema.json"
OUT_DICT = ROOT / "registry" / "dicts.yaml"

# 低基数才去采值样例，避免对 20 万行大表做 GROUP BY 全扫
LOW_CARD_MAX = 40
SKIP_SAMPLE_COLS = {"id", "tenant_id", "create_by", "update_by", "sys_org_code"}
TEXT_TYPES = {"varchar", "char", "text", "tinytext", "enum"}


def connect(user: str, password: str, db: str):
    return pymysql.connect(
        host="127.0.0.1",
        port=3306,
        user=user,
        password=password,
        database=db,
        charset="utf8mb4",
        cursorclass=DictCursor,
        autocommit=True,
    )


def fetch_tables(conn, db: str) -> list[str]:
    with conn.cursor() as cur:
        cur.execute(
            "SELECT table_name AS t FROM information_schema.tables "
            "WHERE table_schema=%s AND table_name LIKE 'wms\\_%%' ORDER BY table_name",
            (db,),
        )
        return [r["t"] for r in cur.fetchall()]


def fetch_columns(conn, db: str) -> dict[str, list[dict]]:
    with conn.cursor() as cur:
        cur.execute(
            "SELECT table_name AS tbl, column_name AS col, column_type AS ctype, "
            "data_type AS dtype, is_nullable AS nullable, column_key AS ckey, "
            "column_comment AS ccomment, column_default AS cdefault "
            "FROM information_schema.columns WHERE table_schema=%s "
            "AND table_name LIKE 'wms\\_%%' ORDER BY table_name, ordinal_position",
            (db,),
        )
        grouped: dict[str, list[dict]] = defaultdict(list)
        for r in cur.fetchall():
            grouped[r["tbl"]].append(
                {
                    "name": r["col"],
                    "type": r["ctype"],
                    "data_type": r["dtype"],
                    "nullable": r["nullable"] == "YES",
                    "key": r["ckey"] or "",
                    "cn": (r["ccomment"] or "").strip(),
                    "default": r["cdefault"],
                }
            )
        return grouped


def fetch_row_counts(conn, db: str) -> dict[str, int]:
    """精确 count：表不大（含造数后 20 万行的流水），一次性算清楚，供 prompt 与检索排序用。"""
    result = {}
    with conn.cursor() as cur:
        cur.execute(
            "SELECT table_name AS t FROM information_schema.tables "
            "WHERE table_schema=%s AND table_name LIKE 'wms\\_%%' ORDER BY table_name",
            (db,),
        )
        names = [r["t"] for r in cur.fetchall()]
    for t in names:
        try:
            with conn.cursor() as cur:
                cur.execute(f"SELECT COUNT(*) AS c FROM `{t}`")
                result[t] = int(cur.fetchone()["c"])
        except Exception:
            result[t] = -1
    return result


def fetch_value_samples(conn, table: str, columns: list[dict]) -> dict[str, list]:
    """只对低基数字符串列采值：这类值（状态、类型、货主名）是 NL2SQL 最容易踩坑的地方。"""
    samples: dict[str, list] = {}
    for c in columns:
        if c["data_type"] not in TEXT_TYPES or c["name"] in SKIP_SAMPLE_COLS:
            continue
        col = c["name"]
        try:
            with conn.cursor() as cur:
                cur.execute(
                    f"SELECT `{col}` AS v, COUNT(*) AS n FROM `{table}` "
                    f"WHERE `{col}` IS NOT NULL AND `{col}` <> '' "
                    f"GROUP BY `{col}` ORDER BY n DESC LIMIT %s",
                    (LOW_CARD_MAX + 1,),
                )
                rows = cur.fetchall()
        except Exception:
            continue
        if not rows or len(rows) > LOW_CARD_MAX:
            continue  # 高基数（单号、编码）不采样，喂给模型只会污染 prompt
        samples[col] = [r["v"] for r in rows]
    return samples


def fetch_dicts(conn) -> dict[str, dict[str, str]]:
    """字典表只在构建期读一次，落成静态 YAML，运行时不碰 sys_* 表。"""
    with conn.cursor() as cur:
        cur.execute(
            "SELECT d.dict_code AS code, i.item_value AS v, i.item_text AS t "
            "FROM sys_dict_item i JOIN sys_dict d ON d.id = i.dict_id "
            "WHERE d.dict_code LIKE '%%status%%' OR d.dict_code IN "
            "('task_type','transaction_type','shipment_type','alert_level','process_status') "
            "ORDER BY d.dict_code, i.sort_order"
        )
        out: dict[str, dict[str, str]] = defaultdict(dict)
        for r in cur.fetchall():
            out[r["code"]][str(r["v"])] = str(r["t"])
        return dict(out)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--user", default="root")
    ap.add_argument("--password", default="123456")
    ap.add_argument("--db", default="xingchenwms")
    args = ap.parse_args()

    conn = connect(args.user, args.password, args.db)
    tables = fetch_tables(conn, args.db)
    columns = fetch_columns(conn, args.db)
    counts = fetch_row_counts(conn, args.db)

    schema = {"db": args.db, "generated_by": "scripts/extract_schema.py", "tables": {}}
    for t in tables:
        cols = columns.get(t, [])
        schema["tables"][t] = {
            "columns": cols,
            "row_count": counts.get(t, -1),
            "value_samples": fetch_value_samples(conn, t, cols),
            "no_comment_columns": [c["name"] for c in cols if not c["cn"]],
        }

    dicts = fetch_dicts(conn)
    conn.close()

    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUT_JSON.write_text(json.dumps(schema, ensure_ascii=False, indent=2), encoding="utf-8")

    lines = [
        "# 自动生成：scripts/extract_schema.py",
        "# 用途：把字典 code 翻译成中文。运行时服务无 sys_* 权限，只能靠这份静态映射。",
        "dicts:",
    ]
    for code, items in sorted(dicts.items()):
        lines.append(f"  {code}:")
        for v, t in items.items():
            lines.append(f'    "{v}": "{t}"')
    OUT_DICT.write_text("\n".join(lines) + "\n", encoding="utf-8")

    total_cols = sum(len(v["columns"]) for v in schema["tables"].values())
    no_comment_tables = [t for t in tables if not any(c["cn"] for c in columns[t])]
    print(f"表: {len(tables)}  列: {total_cols}")
    print(f"列无注释: {sum(len(v['no_comment_columns']) for v in schema['tables'].values())}")
    print(f"字典: {len(dicts)} 组")
    print(f"行数 Top5: {sorted(counts.items(), key=lambda x: -x[1])[:5]}")
    print(f"输出: {OUT_JSON}\n      {OUT_DICT}")


if __name__ == "__main__":
    main()
