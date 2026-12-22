import logging

from fastapi import APIRouter

from graphs import evaluation_graph
from schemas.evaluation import DecisionParseRequest, EvaluationResumeRequest, EvaluationRunRequest
from services import decision_service
from utils.response import fail, ok

logger = logging.getLogger(__name__)

router = APIRouter(tags=["AI 评估工作流"])


@router.post("/evaluation/run")
async def run(payload: EvaluationRunRequest):
    """启动七节点评估图，跑到第一个中断点返回当前状态。"""
    try:
        return ok(await evaluation_graph.start_run(payload))
    except Exception as exc:
        logger.exception("启动评估失败")
        return fail(f"评估启动失败：{exc}", code=500)


@router.post("/evaluation/threads/{thread_id}/resume")
async def resume(thread_id: str, payload: EvaluationResumeRequest):
    """恢复评估：报价事件或人工确认事件。"""
    try:
        return ok(await evaluation_graph.resume_run(thread_id, payload))
    except Exception as exc:
        logger.exception("恢复评估失败")
        return fail(f"评估恢复失败：{exc}", code=500)


@router.post("/evaluation/decision/parse")
async def parse_decision(payload: DecisionParseRequest):
    """把采购员对 AI 建议的回复解析成 CONFIRM/SELECT/REJECT/UNCLEAR。"""
    try:
        return ok(await decision_service.parse_decision(payload.thread_id, payload.text, payload.hint))
    except ValueError as exc:
        return fail(str(exc), code=400)
    except Exception as exc:
        logger.exception("决策解析失败")
        return fail(f"决策解析失败：{exc}", code=500)


@router.get("/evaluation/threads/{thread_id}")
async def state(thread_id: str):
    try:
        return ok(await evaluation_graph.get_state(thread_id))
    except Exception as exc:
        return fail(f"读取评估状态失败：{exc}", code=404)
