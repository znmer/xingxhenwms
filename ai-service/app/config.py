"""集中配置：所有可调项都从环境变量来，换模型/换库不改代码。"""

from __future__ import annotations

from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict

BASE_DIR = Path(__file__).resolve().parent.parent


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=str(BASE_DIR / ".env"), env_file_encoding="utf-8", extra="ignore"
    )

    # 服务
    ai_host: str = "0.0.0.0"
    ai_port: int = 8000
    ai_debug: bool = True

    # 只读库
    mysql_host: str = "127.0.0.1"
    mysql_port: int = 3306
    mysql_user: str = "ai_readonly"
    mysql_password: str = "ai_readonly_2026"
    mysql_db: str = "xingchenwms"

    # WMS REST
    wms_base_url: str = "http://localhost:8080/jeecg-boot"
    wms_user: str = "admin"
    wms_password: str = "123456"
    wms_signature_secret: str = "dd05f1c54d63749eda95f9fa6d49v442a"
    redis_host: str = "127.0.0.1"
    redis_port: int = 6379

    # 向量库
    pg_dsn: str = "postgresql://postgres:postgres@127.0.0.1:5433/ai_kb"
    # auto = 连得上 Postgres 就用 pgvector，连不上自动落 SQLite（零依赖）；
    # 也可以显式指定 pg / sqlite。语料几百块时 SQLite 的暴力余弦比 HNSW 更准且更快。
    vector_backend: str = "auto"
    kb_sqlite_path: str = ""

    # 模型
    sql_llm_base_url: str = "https://api.deepseek.com/v1"
    sql_llm_api_key: str = ""
    sql_llm_model: str = "deepseek-chat"

    chat_llm_base_url: str = "https://dashscope.aliyuncs.com/compatible-mode/v1"
    chat_llm_api_key: str = ""
    chat_llm_model: str = "qwen-plus"

    # 嵌入与重排：主用智谱（embedding-3 / rerank），备用可指回 DashScope。
    # 之所以做成两级：上一版全押 DashScope，账号欠费后 RAG 直接 0%，
    # 表现出来像代码 BUG，实际是外部依赖单点。
    embed_base_url: str = "https://open.bigmodel.cn/api/paas/v4"
    embed_api_key: str = ""
    embed_model: str = "embedding-3"
    embed_dim: int = 1024

    embed_fallback_base_url: str = "https://dashscope.aliyuncs.com/compatible-mode/v1"
    embed_fallback_api_key: str = ""
    embed_fallback_model: str = "text-embedding-v3"

    rerank_api_url: str = "https://open.bigmodel.cn/api/paas/v4/rerank"
    rerank_api_key: str = ""
    rerank_model: str = "rerank"
    # 请求/响应结构按供应商区分：dashscope 是 input.query + output.results，
    # zhipu 是顶层 query/documents + 顶层 results（且分数是 logits，不是 0~1 概率）
    rerank_style: str = "zhipu"

    # RAG 门控。三档信号，按供应商能力自动选：
    #   重排给概率（0~1，DashScope）→ 比 rag_min_score
    #   重排给 logits（智谱）       → 比 rerank_min_logit（同供应商内可比）
    #   重排不可用                  → 退回嵌入余弦（跨供应商可比）
    rag_min_score: float = 0.35
    rerank_min_logit: float = 16.5
    rag_vec_min: float = 0.55
    rag_vec_low: float = 0.40

    # 安全与限额
    max_rows: int = 200
    sql_timeout_ms: int = 5000
    max_repair: int = 2
    # Agent 编排：max_steps 是**轮数**（一轮可并发多个工具），batch_max 是单轮工具上限。
    # 之所以把"轮"和"步"分开：实测工具只跑 5~30ms，每次规划 LLM 要 1.3s，
    # 把两个互不依赖的查询拆成两轮，等于白付 1.3s。允许一次给全，就是省这个钱。
    agent_max_steps: int = 6
    agent_batch_max: int = 3
    agent_parallel: bool = True
    # plan = 一次性规划后并发执行（默认，2 次 LLM）；react = 逐轮观察（保留做对比实验）
    agent_mode: str = "plan"
    agent_tool_timeout: int = 8
    ai_allow_write: bool = False

    @property
    def registry_dir(self) -> Path:
        return BASE_DIR / "registry"

    @property
    def corpus_dir(self) -> Path:
        return BASE_DIR / "corpus"


settings = Settings()
