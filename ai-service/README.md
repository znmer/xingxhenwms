# AI 问数助手（ai-service）

挂在星宸 WMS 旁边的 Python 服务，提供三条链路：

| 链路 | 入口 | 干什么 |
|---|---|---|
| 查数 | `POST /ai/query` | 自然语言 → 只读 SQL → 表格 + 中文结论 |
| 问答 | `POST /ai/ask` | 仓储 SOP 检索问答（RAG），强制引用、无据拒答 |
| 多步 | `POST /ai/agent` | 调工具查多份数据再给建议；写操作需人工确认 |

完整设计见 `../docs/03-AI问数助手-实施方案.md`，运维细则见 `../docs/04-AI助手-运维手册.md`。

---

## 最小启动

只需要 **MySQL + 一个模型 Key**。向量库默认用本地 SQLite，不需要 Docker。

```bash
cd ai-service
python -m venv .venv
.venv/Scripts/pip install -r requirements.txt        # macOS/Linux 用 .venv/bin/pip

cp .env.example .env                                  # 然后填 API Key
.venv/Scripts/python -m app.rag.indexer               # 建知识库索引（首次必做）
.venv/Scripts/python -m uvicorn app.main:app --port 8000
```

打开 <http://localhost:8000/ai/docs> 是接口文档，`/ai/health` 分开报四类外部依赖的状态。

### `.env` 最少要填三项

```ini
SQL_LLM_API_KEY=...      # 生成 SQL
CHAT_LLM_API_KEY=...     # 生成回答 / Agent 规划（可以和上面同一个）
EMBED_API_KEY=...        # 向量召回（建索引和检索都要）
```

`MYSQL_*` 默认连本机 `xingchenwms` 库的 `ai_readonly` 账号，建号脚本在
`scripts/make_readonly_user.sql`（逐表 GRANT，MySQL 不支持表级通配符）。

### 想用 pgvector（可选）

```bash
cd ai-service
docker compose up -d             # 仓库内自带 compose，映射到宿主机 5433
.venv/Scripts/python -m app.rag.indexer
```

`VECTOR_BACKEND=auto`（默认）会自动判断：Postgres 连得上且已有索引就用 pgvector，
否则落 `data/kb.sqlite3`。语料几百块时 SQLite 的暴力余弦比 HNSW 更准也更快。

---

## 评测

```bash
.venv/Scripts/python -m eval.runner                      # 全量 146 条
.venv/Scripts/python -m eval.runner --type agent          # 只跑多步
.venv/Scripts/python -m eval.runner --dataset heldout.jsonl --tag heldout   # 换验收集
.venv/Scripts/python -m pytest -q                         # 54 个单测，不调模型
```

报告写到 `eval/reports/`，同名的 `.md` 是人读的摘要。

| 集 | 规模 | 用途 |
|---|---|---|
| `eval/dataset.jsonl` | 146（查数 60 / 问答 30 / 多步 30 / 对抗 26） | 调优集，反复调过，只代表上限 |
| `eval/heldout.jsonl` | 40（16/10/8/6） | 验收集，先跑再改；对外报这组 |

当前实测（2026-12-02）：调优集核心 120/120、对抗 26/26；held-out 34/34。
各链路 P95：查数 2.5s、问答 2.1~2.7s、多步 3.4s。

---

## 目录

```
app/
  main.py          FastAPI 入口（同步 / SSE 流式 / trace 回放）
  router.py        意图路由 + 安全前置拦截（越界请求不进任何链路）
  config.py        全部配置项，改行为先改这里
  db.py            只读连接池（会话级 READ ONLY + 执行超时）
  llm.py           chat / embed / rerank 三个客户端，带主备兜底
  nl2sql/          查数链路：检索 → 生成 → AST 校验 → 权限注入 → 自修复
  rag/             问答链路：切分 → 索引 → 混合召回 → 重排 → 门控 → 引用
  agent/           多步链路：计划 → 并发工具 → 汇总（写操作干跑 + 确认）
registry/          语义层 YAML（表 32 / join 68 / 指标 23 / 同义词 / fewshot）
corpus/sop/        SOP 语料（16 篇，切 68 块）
eval/              数据集、评测器、快照、报告
tests/             单测（49 + 18 + 5，全离线）
```

---

## 三个容易踩的坑

1. **改完 `registry/*.yaml` 一定跑 `pytest`**：YAML 重复键会静默覆盖，一个 `note: **粗体**`
   能让整个语义层加载失败、所有题 0ms 全错，而报错信息完全不指向 YAML。
2. **换嵌入模型必须重建索引**：维度或语义空间变了，老向量不可用。
3. **换重排供应商必须重新标定门控阈值**：zhipu 给 logits（17~25 相关），dashscope 给 0~1 概率，
   同一句无关文档在 zhipu 下也能拿 0.99。阈值照抄等于门控失效。
