from typing import Any, Literal

from pydantic import BaseModel, Field


class EvaluationRunRequest(BaseModel):
    """Java 发起一次评估：run_id/thread_id 由 Java 生成，AI 只按 thread 跑图。"""

    run_id: int
    thread_id: str
    demand_id: int
    deadline_hours: int = 72
    candidate_limit: int = 5


class EvaluationResumeRequest(BaseModel):
    """恢复：等报价事件（QUOTES_READY/QUOTES_TIMEOUT）或人工决策（HUMAN_DECISION）。"""

    event: Literal["QUOTES_READY", "QUOTES_TIMEOUT", "HUMAN_DECISION"] = "QUOTES_READY"
    decision: Literal["CONFIRM", "REJECT"] | None = None
    comment: str | None = None
    selected_supplier_id: int | None = None
    quotes: list[dict[str, Any]] = Field(default_factory=list)


class DecisionParseRequest(BaseModel):
    """人工决策自然语言解析：用户对 AI 比选建议的回复。"""

    thread_id: str
    text: str
    hint: str | None = None


class EvaluationStateView(BaseModel):
    status: str | None = None
    next_nodes: list[str] = Field(default_factory=list)
    inquiry_id: int | None = None
    recommended_supplier_id: int | None = None
