"""LangGraph 七节点评估图：状态持久化在 PostgreSQL，重启后可从断点继续。

节点顺序：解析需求 → 检索候选 → 校验资质 → 创建询价（中断等报价）
          → 比价打分 → 人工确认（中断等人）→ 生成最终结论
"""

import asyncio
import logging
from typing import Any

from langgraph.checkpoint.postgres.aio import AsyncPostgresSaver
from langgraph.graph import END, START, StateGraph
from psycopg_pool import AsyncConnectionPool

from config.settings import settings
from graphs import nodes
from graphs.state import EvaluationState
from schemas.evaluation import EvaluationResumeRequest, EvaluationRunRequest
from services import tool_service

logger = logging.getLogger(__name__)

_pool: AsyncConnectionPool | None = None
_graph: Any = None
_lock = asyncio.Lock()


def _build_graph(checkpointer: AsyncPostgresSaver):
    builder = StateGraph(EvaluationState)
    builder.add_node("parse_demand", nodes.parse_demand_node)
    builder.add_node("retrieve_candidates", nodes.retrieve_candidates_node)
    builder.add_node("verify_qualifications", nodes.verify_qualifications_node)
    builder.add_node("create_inquiry", nodes.create_inquiry_node)
    builder.add_node("compare_quotes", nodes.compare_quotes_node)
    builder.add_node("manual_confirm", nodes.confirm_gate_node)
    builder.add_node("finalize", nodes.finalize_node)

    builder.add_edge(START, "parse_demand")
    builder.add_conditional_edges("parse_demand", nodes.route_after_parse,
                                  {"continue": "retrieve_candidates", "end": END})
    builder.add_edge("retrieve_candidates", "verify_qualifications")
    builder.add_conditional_edges("verify_qualifications", nodes.route_after_verify,
                                  {"continue": "create_inquiry", "end": END})
    builder.add_edge("create_inquiry", "compare_quotes")
    builder.add_edge("compare_quotes", "manual_confirm")
    builder.add_conditional_edges("manual_confirm", nodes.route_after_gate,
                                  {"finalize": "finalize", "retry": "retrieve_candidates", "end": END})
    builder.add_edge("finalize", END)

    # 两处中断点：创建询价后等报价、打分后等人工确认
    return builder.compile(checkpointer=checkpointer,
                           interrupt_after=["create_inquiry"],
                           interrupt_before=["manual_confirm"])


async def init_graph() -> Any:
    """启动时初始化连接池与检查点表；重复调用只初始化一次。"""
    global _pool, _graph
    async with _lock:
        if _graph is not None:
            return _graph
        pool = AsyncConnectionPool(
            conninfo=settings.pg_dsn,
            open=False,
            max_size=6,
            kwargs={"autocommit": True, "prepare_threshold": 0},
        )
        await pool.open()
        saver = AsyncPostgresSaver(pool)
        await saver.setup()
        _pool = pool
        _graph = _build_graph(saver)
        logger.info("LangGraph 评估图初始化完成（检查点存 PostgreSQL）")
        return _graph


async def close_graph() -> None:
    global _pool, _graph
    if _pool is not None:
        await _pool.close()
    _pool = None
    _graph = None


def _config(thread_id: str) -> dict[str, Any]:
    return {"configurable": {"thread_id": thread_id}}


def _snapshot_response(snapshot: Any) -> dict[str, Any]:
    values = snapshot.values or {}
    return {
        "runId": values.get("run_id"),
        "threadId": values.get("thread_id"),
        "status": values.get("status"),
        "next": list(snapshot.next or []),
        "demandId": values.get("demand_id"),
        "inquiryId": values.get("inquiry_id"),
        "candidateCount": len(values.get("candidates") or []),
        "qualifiedCount": len(values.get("qualified") or []),
        "rejected": values.get("rejected") or [],
        "quoteCount": len(values.get("quotes") or []),
        "scores": values.get("scores") or [],
        "supplierScores": values.get("supplier_scores") or [],
        "ranking": values.get("ranking") or [],
        "riskFlags": values.get("risk_flags") or [],
        "recommendedSupplierId": values.get("recommended_supplier_id"),
        "recommendedSupplierName": values.get("recommended_supplier_name"),
        "decision": values.get("decision"),
        "decisionText": values.get("decision_text"),
        "selectedSupplierId": values.get("selected_supplier_id"),
        "reportMd": values.get("report_md"),
        "reportJson": values.get("report_json") or {},
        "error": values.get("error") or None,
    }


async def start_run(payload: EvaluationRunRequest) -> dict[str, Any]:
    """启动一次评估，跑到第一个中断点（等报价或缺供应商）就返回。"""
    graph = await init_graph()
    config = _config(payload.thread_id)
    initial: EvaluationState = {
        "run_id": payload.run_id,
        "thread_id": payload.thread_id,
        "demand_id": payload.demand_id,
        "deadline_hours": payload.deadline_hours,
        "status": "RUNNING",
        "error": "",
        "human_decision": "",
        "human_comment": "",
    }
    await graph.ainvoke(initial, config)
    snapshot = await graph.aget_state(config)
    return _snapshot_response(snapshot)


async def resume_run(thread_id: str, payload: EvaluationResumeRequest) -> dict[str, Any]:
    """从断点恢复：报价到齐/超时继续比价，或人工确认后收尾/重跑。"""
    graph = await init_graph()
    config = _config(thread_id)
    snapshot = await graph.aget_state(config)
    if snapshot is None or not snapshot.values:
        raise RuntimeError("评估线程不存在或已结束")
    values = snapshot.values
    updates: dict[str, Any] = {}

    if payload.event in ("QUOTES_READY", "QUOTES_TIMEOUT"):
        quotes = payload.quotes
        if not quotes:
            inquiry_id = values.get("inquiry_id")
            quotes = await tool_service.fetch_quotes(int(inquiry_id)) if inquiry_id else []
        updates["quotes"] = quotes
    else:
        updates["human_decision"] = (payload.decision or "").upper()
        updates["human_comment"] = payload.comment or ""
        updates["selected_supplier_id"] = payload.selected_supplier_id

    await graph.aupdate_state(config, updates)
    await graph.ainvoke(None, config)
    snapshot = await graph.aget_state(config)
    return _snapshot_response(snapshot)


async def get_state(thread_id: str) -> dict[str, Any]:
    graph = await init_graph()
    snapshot = await graph.aget_state(_config(thread_id))
    if snapshot is None or not snapshot.values:
        raise RuntimeError("评估线程不存在")
    return _snapshot_response(snapshot)
