# 参与开发

这个仓库首先是一个人的学习与求职项目，不追求流程完备，但下面几条是硬要求 ——
都是为了不让「看起来能跑」的东西悄悄坏掉。

## 本地跑起来

```bash
# AI 服务（只需要 MySQL + 一个模型 Key）
cd ai-service
python -m venv .venv
.venv/Scripts/pip install -r requirements.txt
cp .env.example .env          # 填 SQL_LLM_API_KEY / CHAT_LLM_API_KEY / EMBED_API_KEY
.venv/Scripts/python -m app.rag.indexer
.venv/Scripts/python -m uvicorn app.main:app --port 8000
```

全栈（后端 8080 + 前端 3100）见根 README 的「快速开始」。

## 提交前必须做的两件事

```bash
cd ai-service && .venv/Scripts/python -m pytest -q     # 54 条，全部离线，2 秒
```

改了行为就跑对应评测，并把报告留在 `eval/reports/`（只有最终一份入库）：

```bash
.venv/Scripts/python -m eval.runner --type query
.venv/Scripts/python -m eval.runner --dataset heldout.jsonl --type all --tag heldout
```

## 改语义层（registry/*.yaml）的检查清单

语义层是整个查数链路的地基，改错的代价比改代码大得多：

1. **不要出现重复键**。YAML 会静默保留最后一个，前面写的守卫直接失效 ——
   单测 `test_registry_has_no_duplicate_keys` 就是为这个加的。
2. **不要用 `*` / `&` 开头写正文**。`note: **粗体**` 会被当成 YAML 别名，
   整个 registry 加载失败，而报错信息完全不指向 YAML。
3. 新增表要同时给：粒度（一行代表什么）、时间字段、权限归属列、已知坑。
4. 新增 join 要写清基数（1:1 / 1:N），1:N 的关联在聚合时会把金额放大。
5. 改完跑 `pytest`，再跑一遍 `--type query` 看有没有退化。

## 代码约定

- Python：类型标注照现有写法，注释写「为什么」而不是「做了什么」。
- 新增链路能力时，先在 `app/config.py` 加开关，默认值取保守的一侧。
- 涉及权限、写操作、SQL 执行的改动，**必须同时加单测** —— 这三块出问题不会报错，只会悄悄出错。
- 前端沿用 JeecgBoot 的目录与 `defHttp` 封装，不额外引入请求库。

## 提交信息

`<type>: <做了什么>`，type 取 `feat` / `fix` / `docs` / `refactor` / `test` / `chore`。

```
feat: 查数链路支持按储位聚合
fix: LEFT JOIN 下 COUNT(*) 把空行算成 1
docs: 补 held-out 首跑的归因过程
```
