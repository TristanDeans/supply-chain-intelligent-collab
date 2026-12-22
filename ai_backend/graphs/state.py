"""评估图的状态定义：所有节点只读写这个字典，状态由 LangGraph 持久化到 PostgreSQL。"""

from typing import Any, TypedDict


class EvaluationState(TypedDict, total=False):
    # 运行标识
    run_id: int
    thread_id: str
    # 需求
    demand_id: int
    demand: dict[str, Any]
    demand_text: str
    category_codes: list[str]
    keyword: str
    # 候选与资质
    candidates: list[dict[str, Any]]
    qualified: list[dict[str, Any]]
    rejected: list[dict[str, Any]]
    # 询价与报价
    inquiry_id: int | None
    quotes: list[dict[str, Any]]
    # 评分结论
    scores: list[dict[str, Any]]
    supplier_scores: list[dict[str, Any]]
    ranking: list[dict[str, Any]]
    risk_flags: list[dict[str, Any]]
    recommended_supplier_id: int | None
    recommended_supplier_name: str | None
    decision: str
    decision_text: str
    report_md: str
    report_json: dict[str, Any]
    # 询价等待时长（小时）
    deadline_hours: int
    # 人工决策
    human_decision: str
    human_comment: str
    selected_supplier_id: int | None
    gate_result: str
    # 运行状态与错误
    status: str
    error: str
