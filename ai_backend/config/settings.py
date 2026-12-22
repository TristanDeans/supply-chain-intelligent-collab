from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict

BACKEND_DIR = Path(__file__).resolve().parent.parent


class Settings(BaseSettings):
    """全局配置：全部来自 ai_backend/.env，字段名与环境变量名大小写不敏感对应。"""

    model_config = SettingsConfigDict(
        env_file=str(BACKEND_DIR / ".env"),
        env_file_encoding="utf-8",
        extra="ignore",
        case_sensitive=False,
    )

    app_name: str = "linkshu-ai-service"
    server_port: int = 8300
    # Java 单体（内部工具接口与需求数据的权威方）
    auth_base_url: str = "http://127.0.0.1:8080"
    internal_key: str = "linkshu-internal-key-2026"

    # 大模型（OpenAI 兼容）
    mock_llm: bool = False
    llm_model: str = "deepseek-chat"
    llm_api_key: str = ""
    llm_base_url: str = "https://api.deepseek.com/v1"
    llm_temperature: float = 0.7

    # 向量化（bge-m3 1024 维；provider=mock 时用确定性哈希向量）
    embedding_provider: str = "openai"
    embedding_model: str = "BAAI/bge-m3"
    embedding_dim: int = 1024
    embedding_api_key: str = ""
    embedding_base_url: str = "https://api.siliconflow.cn/v1"

    # PostgreSQL + pgvector（本项目自建库 linkshu_vec，不与任何旧库共用）
    database_url: str = "postgresql+psycopg2://postgres:123456@localhost:5432/linkshu_vec"

    # 评估流程参数：报价等待时长由 Java 询价单决定，这里只放兜底上限
    evaluation_candidate_limit: int = 5
    evaluation_chunk_top_k: int = 60
    evaluation_report_with_llm: bool = True

    @property
    def async_database_url(self) -> str:
        """把同步驱动写法统一换成 asyncpg。"""
        url = self.database_url
        if url.startswith("postgresql+psycopg2://"):
            return url.replace("postgresql+psycopg2://", "postgresql+asyncpg://", 1)
        if url.startswith("postgresql://"):
            return url.replace("postgresql://", "postgresql+asyncpg://", 1)
        return url

    @property
    def pg_dsn(self) -> str:
        """libpq 连接串：给 LangGraph 的 PostgreSQL 检查点用（psycopg 不认 sqlalchemy 前缀）。"""
        url = self.database_url
        for prefix in ("postgresql+psycopg2://", "postgresql+asyncpg://"):
            if url.startswith(prefix):
                return "postgresql://" + url[len(prefix):]
        return url

    @property
    def llm_enabled(self) -> bool:
        return (not self.mock_llm) and bool(self.llm_api_key)

    @property
    def embedding_enabled(self) -> bool:
        return self.embedding_provider.lower() == "openai" and bool(self.embedding_api_key)


settings = Settings()
