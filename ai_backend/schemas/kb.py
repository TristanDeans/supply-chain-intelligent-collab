from datetime import date
from typing import Any

from pydantic import BaseModel, Field


class ChunkInput(BaseModel):
    source_type: str = Field(description="PROFILE / PRODUCT / QUALIFICATION")
    source_id: int = 0
    chunk_index: int = 0
    chunk_text: str
    meta: dict[str, Any] = Field(default_factory=dict)


class SupplierChunksRequest(BaseModel):
    """批量为某供应商写入/覆盖检索块（向量由本服务生成）。"""

    chunks: list[ChunkInput]


class SupplierSyncRequest(BaseModel):
    """Java 侧推送的供应商全量资料：本服务负责切块 + 向量化 + 整家覆盖。"""

    profile: dict[str, Any] = Field(default_factory=dict)
    products: list[dict[str, Any]] = Field(default_factory=list)
    qualifications: list[dict[str, Any]] = Field(default_factory=list)


class ChunkSearchRequest(BaseModel):
    query: str
    top_k: int = 8
    category_code: str | None = None
    supplier_ids: list[int] | None = None


class ChunkSearchHit(BaseModel):
    supplier_id: int
    source_type: str
    source_id: int
    chunk_index: int
    chunk_text: str
    meta: dict[str, Any] = Field(default_factory=dict)
    score: float


class CandidateRequest(BaseModel):
    """候选供应商检索：结构化过滤（Java）+ 语义检索（pgvector）合并。"""

    demand_text: str
    category_codes: list[str] = Field(default_factory=list)
    keyword: str | None = None
    candidate_limit: int = 20
    chunk_top_k: int = 60
    evidence_per_supplier: int = 2


class QualificationCheck(BaseModel):
    ok: bool = False
    missing: list[str] = Field(default_factory=list)
    expired: list[str] = Field(default_factory=list)
    checked_at: date | None = None
