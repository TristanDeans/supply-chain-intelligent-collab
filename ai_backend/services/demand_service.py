import logging
from datetime import date
from decimal import Decimal
from typing import Any

from schemas.demand import DemandParseRequest
from services import llm_service
from config.settings import settings

logger = logging.getLogger(__name__)


def _to_iso(value: Any) -> str | None:
    if value is None:
        return None
    if isinstance(value, (date,)):
        return value.isoformat()
    text = str(value).strip()
    return text or None


def _normalize(payload: dict[str, Any], source: str) -> dict[str, Any]:
    """把模型输出收敛成固定结构；数量缺失视为需要澄清。"""
    raw_items = payload.get("items") or []
    items: list[dict[str, Any]] = []
    for raw in raw_items:
        name = (raw.get("materialName") or raw.get("material_name") or "").strip()
        quantity_raw = raw.get("quantity")
        try:
            quantity = Decimal(str(quantity_raw)) if quantity_raw is not None else None
        except Exception:
            quantity = None
        if not name or quantity is None or quantity <= 0:
            continue
        items.append({
            "material_name": name,
            "spec": (raw.get("spec") or None),
            "quantity": str(quantity),
            "unit": (raw.get("unit") or "个").strip() or "个",
            "target_price": str(raw["targetPrice"]) if raw.get("targetPrice") not in (None, "") else None,
            "expected_delivery_date": _to_iso(raw.get("expectedDeliveryDate") or raw.get("expected_delivery_date")),
        })

    questions = [str(q) for q in (payload.get("questions") or []) if str(q).strip()]
    need_clarification = bool(payload.get("needClarification")) or not items
    if not items and not questions:
        questions = ["没能识别出明确的物料与数量，请补充物料名称、规格和数量。"]
    return {
        "items": items,
        "need_clarification": need_clarification,
        "questions": questions,
        "summary": payload.get("summary"),
        "source": source,
        "model": settings.llm_model if source == "llm" else "mock",
    }


async def parse_demand(payload: DemandParseRequest) -> dict[str, Any]:
    """需求解析：优先真实大模型，失败或未配置时退化为规则解析。"""
    user_prompt = (
        f"采购需求原文：{payload.raw_text}\n"
        f"标题：{payload.title or '无'}\n"
        f"期望到货日期：{payload.expected_delivery_date or '未指定'}\n"
        f"收货地址：{payload.delivery_address or '未指定'}"
    )
    if not settings.llm_enabled:
        return _normalize(llm_service.mock_demand_parse(payload.raw_text), "mock")
    try:
        result = await llm_service.chat_json(llm_service.SYSTEM_PROMPT, user_prompt)
        return _normalize(result, "llm")
    except Exception as exc:  # 大模型不稳定时不能让整条需求流程挂掉
        logger.warning("需求解析调用大模型失败，退化为规则解析：%s", exc)
        normalized = _normalize(llm_service.mock_demand_parse(payload.raw_text), "mock")
        normalized["questions"] = normalized["questions"] + [f"大模型解析失败，已按规则抽取，请人工核对（{exc}）"]
        return normalized
