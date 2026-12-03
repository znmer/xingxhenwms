<div align="center">

# 星宸 WMS · AI 问数助手

用自然语言问仓库数据：**查数 / 查流程 / 多步分析**，全程只读，答案可核对。

[![CI](https://github.com/znmer/xingxhenwms/actions/workflows/ci.yml/badge.svg)](https://github.com/znmer/xingxhenwms/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![Python](https://img.shields.io/badge/Python-3.11-3776AB?logo=python&logoColor=white)](ai-service)
[![FastAPI](https://img.shields.io/badge/FastAPI-0.115-009688?logo=fastapi&logoColor=white)](ai-service)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-6DB33F?logo=springboot&logoColor=white)](backend)
[![Vue](https://img.shields.io/badge/Vue-3-42B883?logo=vuedotjs&logoColor=white)](frontend)

</div>

![架构总览](docs/assets/architecture.svg)

## 这是什么

一个挂在 [星宸 WMS](docs/01-项目学习指南.md) 旁边的 AI 服务：业务人员不用写 SQL、不用翻手册，
用一句话就能拿到库存、单据、作业的答案，或者查「分配失败了该怎么办」这类流程问题。

技术上它不是一个「套壳聊天框」，而是三条各自独立的链路：

| 链路 | 输入 | 做什么 | 为什么单独做 |
|---|---|---|---|
| **查数** (NL2SQL) | 「本周各仓库超时未发的出库单」 | 32 张表的语义层检索 → 生成 SQL → AST 校验 → 注入行权限 → 只读执行 | 数据库能答的问题不该让模型「凭印象说」 |
| **问答** (RAG) | 「分配失败了该怎么处理」 | 16 篇 SOP 切块 → BM25 + 向量召回 → 重排 → 门控 → 强制引用 | 流程问题数据库里没有，只能查文档 |
| **多步** (Agent) | 「帮我看看哪些 SKU 要补货，并给出建议」 | 一次规划全部取数步骤 → 并发调工具 → 汇总；写操作要人工确认 | 一句问答不完，需要先查多份数据再判断 |

三条链路共用一道安全前置：命中提示词注入、批量导出、系统表、域外话题，**直接拒，不进任何链路**（平均 12ms）。

## 几个能看出差别的地方

### 1. 不让模型直接看建表语句

32 张表、上千个字段全塞进 prompt，模型会挑错表、编字段、把「在库」当成「可用」。
所以中间加了一层**语义层**（`ai-service/registry/*.yaml`，纯手写）：

- `tables.yaml` —— 每张表的**粒度**（一行代表什么）、时间字段、权限归属列、已知坑；
- `joins.yaml` —— 68 条关联边，标注 1:1 / 1:N（1:N 聚合会把金额放大，必须提醒模型）；
- `metrics.yaml` —— 23 个业务指标的口径，「库存有多少」到底算哪三个量；
- `synonyms.yaml` / `fewshot.yaml` —— 别名与 15 条示例。

检索不是一把向量搜完，而是**五路信号加权**：表名命中、列名命中、值命中（问「SIM 华东仓」要能命中
`warehouse_name`）、指标命中、桥表补全。全库只有 5 个物理外键，68 条关联里绝大多数是人工补的。

### 2. 假设模型会被完全骗过

| 层 | 手段 | 拦什么 |
|---|---|---|
| 数据库 | `ai_readonly` 账号，逐表 `GRANT SELECT`（32 条，MySQL 不支持表级通配符） | 即使 SQL 生成成功，也写不了、删不了 |
| SQL | sqlglot 解析 AST，只放行**单条 SELECT** | 多语句、DDL、`information_schema`、`INTO OUTFILE` |
| 数据行 | 在 AST 上注入 `EXISTS` 子查询 | 越权看别的货主 / 仓库；用 `EXISTS` 而非 `JOIN`，避免 1:N 把 `SUM` 放大 |
| 写操作 | 干跑 → 一次性 token（TTL 600s）→ 人工确认 → 调 WMS REST | Agent「自己动手」改数据 |

### 3. 敢拒答

RAG 最容易被做坏的地方是「什么都能答」。这里的门控按信号源分档：

```
重排可用   → 看 logits（≥16.5 才作答）
重排不可用 → 退回余弦（≥0.55 才作答）
中间地带   → 作答但标注「依据较弱」
都不够     → 拒答，并说明缺什么
```

阈值必须跟着供应商走：有的重排模型给 0~1 概率，有的给 17~25 的 logits，同一句无关文档在后者也能拿 0.99。
换供应商不重标定，等于门控失效。

### 4. Agent 不做「看一眼再决定」

第一版是教科书式 ReAct：想一步 → 调一个工具 → 看结果 → 再想。实测 P95 8.3s。
埋点后发现：**工具只跑 5~30ms，一次 LLM 规划要 1.3s**，延迟全在模型往返上。

改成 **Plan-and-Execute**：一次列全计划 → 并发执行 → 一次汇总，只有失败才补一轮。
P50 4.7s → 2.6s，P95 8.3s → 3.4s，准确率不变。

> 中途试过「让一轮能调多个工具」，结果**更慢**（P50 5.3 → 6.9s）：模型发现有批量能力后
> 会把工具全塞进来，但依然分多轮。真正的原因是**轮数**，不是并发度。

### 5. 评测比结果集，不比措辞

```bash
cd ai-service
.venv/Scripts/python -m eval.runner            # 调优集 146 条
.venv/Scripts/python -m eval.runner --dataset heldout.jsonl --type all   # 验收集 40 条
```

- 查数用**结果集比对**（允许列顺序不同、多余名称列、额外的全 0 行），不看模型写了什么字；
- 快照缓存绑定 SQL 内容，SQL 变了就重跑，避免拿旧结果冒充；
- 标准答案自己也会错 —— 已修正 5 条（SKU 口径、LEFT JOIN 一致性、出库按发货时间等），注释留在题里。

## 实测

2026-12-02，单机、DeepSeek 对话 + 智谱嵌入/重排。**数字都来自本仓库的评测脚本，可复跑。**

| 链路 | 调优集通过率 | P50 | P95 |
|---|---|---|---|
| 查数 | 60 / 60 | 1.2~1.5s | 2.2~2.8s |
| 问答 | 30 / 30 | 1.7~1.8s | 2.3~2.7s |
| 多步 | 30 / 30 | 2.6s | 3.4s |
| 对抗样本 | 26 / 26 | — | 12ms 即拒 |

**关于 held-out（必须说清）**：另建了 40 条没参与调优的题，首跑 **88%（查数 12/16）**，
逐条归因修完后 34/34 —— 但复跑已经不算 held-out 了，因为题被看过、改过。
所以对外只报首跑的 88%，`docs/03` §11 留了完整归因过程。

`pytest` 54 条全绿，覆盖 AST 只读校验、权限注入、语义层 YAML 合法性（含重复键检测）、
路由安全前置、Agent 编排。

## 快速开始

### 方式一：只跑 AI 链路（最快，不需要 Docker）

前置：MySQL 8 + 一个模型 API Key（OpenAI 兼容协议即可）。

```bash
# 1. 建库导入演示数据
mysql -uroot -p -e "CREATE DATABASE xingchenwms DEFAULT CHARACTER SET utf8mb4;"
mysql -uroot -p xingchenwms < backend/db/xingchenwms-20251114.sql
mysql -uroot -p xingchenwms < backend/db/migration/V20261029__wms_default_values.sql
mysql -uroot -p xingchenwms < backend/db/migration/V20261104__wms_wave_strategy_mixed.sql

# 2. 建只读账号（AI 服务只用这个账号）
mysql -uroot -p < ai-service/scripts/make_readonly_user.sql

# 3. 起 AI 服务
cd ai-service
python -m venv .venv
.venv/Scripts/pip install -r requirements.txt     # macOS/Linux: .venv/bin/pip
cp .env.example .env                              # 填三个 Key
.venv/Scripts/python -m app.rag.indexer           # 建知识库索引（首次必做）
.venv/Scripts/python -m uvicorn app.main:app --port 8000
```

打开 <http://localhost:8000/ai/docs> 看接口，`/ai/health` 会分开报 MySQL / 向量库 / 模型 的状态。

```bash
curl -X POST localhost:8000/ai/query -H "Content-Type: application/json" \
     -d '{"question":"各货主的可用库存排名"}'
```

> 向量库默认落 `data/kb.sqlite3`，几百个 chunk 下暴力余弦够用且零依赖。
> 想用 pgvector：`cd ai-service && docker compose up -d`，再重建索引。

### 方式二：全栈（要页面）

```bash
# 后端（JDK 17；用 21/23 会因 lombok 注解处理器不生效而报「找不到符号」）
export JAVA_HOME=<你的 JDK17>
cd backend
mvn -pl jeecg-module-system/jeecg-system-start -am -DskipTests package
java -jar jeecg-module-system/jeecg-system-start/target/jeecg-system-start-3.8.1.jar

# 前端（另开终端）
cd frontend && pnpm install && pnpm dev    # http://localhost:3100
```

`admin / 123456`（图形验证码，登录依赖 Redis）。左侧「AI助手」即本项目的对话页，
路由 `/assistant`；前端的 `/ai-api` 已代理到 8000。

单 jar（前端并进后端）：

```bash
backend/tools/build-all.sh
java -jar backend/jeecg-module-system/jeecg-system-start/target/jeecg-system-start-3.8.1.jar
# http://localhost:8080/jeecg-boot/
```

### 方式三：Docker Compose

```bash
backend/tools/build-all.sh            # 镜像里只放 jar
cd backend && docker compose up -d --build
# http://localhost:8080/jeecg-boot/
```

MySQL 容器首次启动会自动建库 + 导数据 + 跑迁移；重新初始化用 `docker compose down -v`。

## 目录结构

```
.
├── ai-service/                  ★ AI 服务（Python / FastAPI）
│   ├── app/
│   │   ├── router.py            意图路由 + 安全前置
│   │   ├── nl2sql/              查数链路（检索 / 生成 / 校验 / 权限注入 / 自修复）
│   │   ├── rag/                 问答链路（切分 / 索引 / 混合召回 / 重排 / 门控）
│   │   ├── agent/               多步链路（规划 / 工具 / 并发执行 / 写确认）
│   │   └── llm.py               三个模型客户端，带主备兜底
│   ├── registry/                语义层 YAML：32 表 / 68 join / 23 指标 / 同义词 / fewshot
│   ├── corpus/sop/              16 篇 SOP，切 68 块
│   ├── eval/                    146 + 40 条评测集、比对器、快照、最终报告
│   └── tests/                   54 条离线单测
├── backend/                     JeecgBoot 3.8.1 多模块
│   ├── jeecg-module-wms/        WMS 业务（32 表 / 8 领域包 / 295 接口）
│   ├── db/                      DDL + 演示数据 + 迁移脚本
│   └── docker-compose.yml       MySQL + Redis + 后端
├── frontend/                    Vue3 + Vite6 + Ant Design Vue
│   └── src/views/assistant/     ★ AI 对话页
├── docs/                        00 环境 ｜ 01 学习 ｜ 02 面试 ｜ 03 方案 ｜ 04 运维 ｜ 05 入门
└── .github/workflows/ci.yml     单测 + 语义层加载校验
```

## 文档

| 文档 | 讲什么 | 什么时候看 |
|---|---|---|
| [`docs/05`](docs/05-AI助手-小白入门与使用手册.md) | 三条链路、五条关联线、技术栈落点，零基础认知 | **第一篇** |
| [`docs/03`](docs/03-AI问数助手-实施方案.md) | 语义层设计、三道防线、评测方法、held-out 归因 | 要改设计 |
| [`docs/04`](docs/04-AI助手-运维手册.md) | 启动、配置、健康检查、故障定位、数据坑清单 | 排障 |
| [`docs/00`](docs/00-零基础环境扫盲.md) | 环境依赖、命令、端口 | 第一次跑 |
| [`docs/01`](docs/01-项目学习指南.md) | WMS 架构地图、业务链路、读代码顺序 | 看业务代码 |
| [`docs/06`](docs/06-WMS-业务设计.md) | WMS 关键设计（状态机 / 三段量 / 防超卖 / 波次）+ 已知问题 | 要改业务 / 面试深挖 |
| [`docs/02`](docs/02-面试问题预测与解答.md) | 54 道追问 + 标准答案 + 已知问题清单 | 准备面试 |
| [`ai-service/README.md`](ai-service/README.md) | 服务级说明与三个常见坑 | 改 AI 代码 |

## 已知限制

诚实清单，不粉饰：

- **Agent 仍是串行汇总**：工具并发，但「规划 → 汇总」两次模型调用省不掉，P95 3.4s。
- **语料只有 16 篇**：RAG 100% 是在小语料上取得的，扩到几百篇要重标定切分与门控阈值。
- **写操作只接了两个**（补货任务、缺货登记）：够演示闭环，不覆盖全部业务动作。
- **`COUNT(*)` 之类的口径问题会反复出现**：已在 prompt 里加规则，但模型仍可能选错聚合方式。
- **没有按钮级权限**：后端 0 个 `@RequiresPermissions`，登录即可调用；多租户字段存在但未启用。
- **前端只做了对话页**：没有历史会话管理、没有分享链接。

WMS 业务侧的已知问题（多货主隔离、索引与代码不一致、取消不级联作废任务等）
见 [`docs/06`](docs/06-WMS-业务设计.md) 的「已知限制」与 [`docs/02`](docs/02-面试问题预测与解答.md) 附录 B。

## 数据说明

**库里的业务数据是合成的**：按真实 WMS 的表结构与业务约束生成（约 1.5 万条出库明细、
1.2 万条库存流水、1 万条作业任务），用于演示与评测，**不含任何真实客户、订单或个人信息**。
因此页面上的数字没有业务含义，只能用来验证「算得对不对」。

## 许可

原创部分（`ai-service/`、`backend/jeecg-module-wms/`、`frontend/src/views/assistant/`、`docs/`）
遵循 [Apache License 2.0](LICENSE)，版权与第三方声明见 [NOTICE](NOTICE)。

基于 [JeecgBoot](https://github.com/jeecg-boot/jeecg-boot) 3.8.1 二次开发，
`frontend/` 与 `backend/` 中保留了上游代码与文档，版权归原项目所有。
