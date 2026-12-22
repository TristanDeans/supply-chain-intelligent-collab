from datetime import date
from decimal import Decimal
from typing import Any

from pydantic import BaseModel, Field


class DemandParseRequest(BaseModel):
    """Java 侧传过来的需求原文与上下文。"""

    demand_id: int | None = None
    title: str | None = None
    raw_text: str
    delivery_address: str | None = None
    expected_delivery_date: date | None = None
    operator_id: int | None = None


class ParsedDemandItem(BaseModel):
    material_name: str
    spec: str | None = None
    quantity: Decimal
    unit: str = "个"
    target_price: Decimal | None = None
    expected_delivery_date: date | None = None


class DemandParseResult(BaseModel):
    items: list[ParsedDemandItem] = Field(default_factory=list)
    need_clarification: bool = False
    questions: list[str] = Field(default_factory=list)
    summary: str | None = None
    model: str | None = None
    source: str = "llm"
    raw: dict[str, Any] | None = None
