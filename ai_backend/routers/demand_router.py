from fastapi import APIRouter

from schemas.demand import DemandParseRequest
from services import demand_service
from utils.response import ok

router = APIRouter(tags=["需求 AI 解析"])


@router.post("/demand/parse")
async def parse_demand(payload: DemandParseRequest):
    """自然语言需求 → 结构化明细；有歧义时返回 need_clarification 与问题列表。"""
    result = await demand_service.parse_demand(payload)
    return ok(result)
