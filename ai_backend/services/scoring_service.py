"""六维比价打分：金额、总分、排名全部由代码计算，大模型只写文字理由。"""

import logging
from datetime import date, datetime
from typing import Any

logger = logging.getLogger(__name__)

# 权重：价格 35 / 资质 20 / 交期 15 / 质量 15 / 历史履约 10 / 风险 5
WEIGHTS: dict[str, float] = {
    "price": 35.0,
    "qualification": 20.0,
    "delivery": 15.0,
    "quality": 15.0,
    "history": 10.0,
    "risk": 5.0,
}

DIMENSION_NAMES = {
    "price": "价格",
    "qualification": "资质",
    "delivery": "交期",
    "quality": "质量",
    "history": "历史履约",
    "risk": "风险",
}


def _pick(data: dict[str, Any] | None, *keys: str) -> Any:
    if not data:
        return None
    for key in keys:
        if key in data and data[key] is not None:
            return data[key]
    return None


def _to_float(value: Any) -> float | None:
    if value in (None, ""):
        return None
    try:
        return float(value)
    except (TypeError, ValueError):
        return None


def _clamp(value: float, low: float = 0.0, high: float = 100.0) -> float:
    return max(low, min(high, value))


def _parse_date(value: Any) -> date | None:
    if not value:
        return None
    try:
        return date.fromisoformat(str(value)[:10])
    except ValueError:
        return None


def _demand_quantity(demand: dict[str, Any]) -> float:
    total = 0.0
    for item in demand.get("items") or []:
        total += _to_float(_pick(item, "quantity")) or 0.0
    return total


def _days_left(expected: date | None) -> int | None:
    if expected is None:
        return None
    return (expected - date.today()).days


def _quote_of(quote: dict[str, Any]) -> tuple[float, int | None]:
    """返回（报价总额，交货天数）。"""
    return (
        _to_float(_pick(quote, "totalAmount", "total_amount")) or 0.0,
        _pick(quote, "deliveryDays", "delivery_days"),
    )


def _price_score(total: float, min_total: float) -> float:
    if total <= 0 or min_total <= 0:
        return 0.0
    return round(_clamp(min_total / total * 100.0), 2)


def _qualification_score(candidate: dict[str, Any]) -> tuple[float, str]:
    qualification = candidate.get("qualification") or {}
    expired = qualification.get("expired") or []
    missing = qualification.get("missing") or []
    if expired or missing:
        reasons = []
        if missing:
            reasons.append("缺少" + "、".join(missing))
        if expired:
            reasons.append("过期：" + "、".join(expired))
        return 40.0, "；".join(reasons)
    certificates = candidate.get("certificates") or []
    score = 80.0 + min(len(certificates) - 1, 4) * 5.0 if certificates else 80.0
    return round(_clamp(score), 2), f"营业执照齐全且在有效期，提交资质 {len(certificates) or 1} 项"


def _delivery_score(delivery_days: int | None, expected: date | None) -> tuple[float, str]:
    days_left = _days_left(expected)
    if delivery_days is None:
        return 60.0, "供应商未填写交货周期，按 60 分保守估计"
    try:
        days = int(delivery_days)
    except (TypeError, ValueError):
        return 60.0, "交货周期不是有效数字，按 60 分保守估计"
    if days_left is not None and days_left > 0:
        if days <= days_left:
            return 95.0, f"承诺 {days} 天交货，早于需求期望日期（还剩 {days_left} 天）"
        if days <= days_left + 15:
            return 72.0, f"承诺 {days} 天交货，比期望日期晚 {days - days_left} 天"
        return 45.0, f"承诺 {days} 天交货，明显晚于期望日期（还剩 {days_left} 天）"
    if days <= 7:
        return 100.0, f"承诺 {days} 天交货，属于快速交付"
    if days <= 15:
        return 85.0, f"承诺 {days} 天交货，交期正常"
    if days <= 30:
        return 70.0, f"承诺 {days} 天交货，交期偏长"
    return 50.0, f"承诺 {days} 天交货，交期过长"


def _quality_score(candidate: dict[str, Any]) -> tuple[float, str]:
    rating = _to_float(_pick(candidate, "rating_total", "ratingTotal"))
    tag = _pick(candidate, "rating_tag", "ratingTag") or "NEW"
    if rating is None or tag == "NEW":
        return 72.0, "新供应商缺少历史质量数据，按行业均值 72 分估计"
    return round(_clamp(rating * 0.9 + 10), 2), f"供应商综合评级 {rating:.2f}，折算质量分"


def _history_score(candidate: dict[str, Any]) -> tuple[float, str]:
    rating = _to_float(_pick(candidate, "rating_total", "ratingTotal"))
    tag = _pick(candidate, "rating_tag", "ratingTag") or "NEW"
    if tag == "NEW":
        return 60.0, "新供应商暂无到货履约记录，按 60 分估计（后续到货自动重算）"
    if rating is None:
        return 65.0, "缺少评级快照，按 65 分估计"
    return round(_clamp(rating), 2), f"评级快照综合分 {rating:.2f}，反映历史到货准时率与合格率"


def _risk_score(candidate: dict[str, Any], quote: dict[str, Any], demand_qty: float,
                expected: date | None) -> tuple[float, list[str]]:
    score = 100.0
    flags: list[str] = []
    tag = _pick(candidate, "rating_tag", "ratingTag") or "NEW"
    if tag == "NEW":
        score -= 10
        flags.append("新供应商，尚无履约记录")
    delivery_days = _pick(quote, "deliveryDays", "delivery_days")
    if delivery_days is not None:
        try:
            if int(delivery_days) > 30:
                score -= 10
                flags.append(f"交期 {delivery_days} 天偏长")
        except (TypeError, ValueError):
            pass
    valid_until = _parse_date(_pick(quote, "validUntil", "valid_until"))
    if valid_until is not None:
        days = (valid_until - date.today()).days
        if days < 7:
            score -= 15
            flags.append(f"报价有效期仅剩 {days} 天")
        if expected is not None and valid_until < expected:
            score -= 10
            flags.append("报价有效期早于期望到货日期")
    moq = _to_float(_pick(quote, "moq"))
    if moq is not None and demand_qty > 0 and moq > demand_qty:
        score -= 10
        flags.append(f"起订量 {moq:g} 高于需求量 {demand_qty:g}")
    supply_qty = _to_float(_pick(quote, "supplyQty", "supply_qty"))
    if supply_qty is not None and demand_qty > 0 and supply_qty < demand_qty:
        score -= 15
        flags.append(f"可供数量 {supply_qty:g} 少于需求量 {demand_qty:g}")
    return round(_clamp(score, 40.0, 100.0), 2), flags


def score_quotes(demand: dict[str, Any], candidates: list[dict[str, Any]],
                 quotes: list[dict[str, Any]]) -> dict[str, Any]:
    """对每家有效报价做六维打分并排名；返回逐维度打分明细与风险提示。"""
    candidate_index = {int(_pick(item, "supplier_id", "supplierId") or 0): item for item in candidates}
    quote_index: dict[int, dict[str, Any]] = {}
    for quote in quotes:
        supplier_id = int(_pick(quote, "supplierId", "supplier_id") or 0)
        if supplier_id > 0:
            quote_index[supplier_id] = quote

    totals = {sid: _quote_of(quote)[0] for sid, quote in quote_index.items()}
    positive = [value for value in totals.values() if value > 0]
    min_total = min(positive) if positive else 0.0

    expected = _parse_date(_pick(demand, "expectedDeliveryDate", "expected_delivery_date"))
    demand_qty = _demand_quantity(demand)

    supplier_rows: list[dict[str, Any]] = []
    all_scores: list[dict[str, Any]] = []
    risk_flags: list[dict[str, Any]] = []

    for supplier_id, quote in quote_index.items():
        candidate = candidate_index.get(supplier_id) or {"supplier_id": supplier_id}
        name = candidate.get("name") or f"供应商 {supplier_id}"
        total_amount, delivery_days = _quote_of(quote)

        price_score = _price_score(total_amount, min_total)
        price_reason = (f"报价总额 {total_amount:.2f} 元，"
                        f"{'为最低价' if total_amount == min_total else f'比最低价高 {(total_amount - min_total) / min_total * 100:.2f}%'}"
                        if min_total > 0 else "报价总额异常，无法比价")

        qualification_score, qualification_reason = _qualification_score(candidate)
        delivery_score, delivery_reason = _delivery_score(delivery_days, expected)
        quality_score, quality_reason = _quality_score(candidate)
        history_score, history_reason = _history_score(candidate)
        risk_score, flags = _risk_score(candidate, quote, demand_qty, expected)

        dimensions = [
            {"dimension": "price", "score": price_score, "reason": price_reason,
             "evidence": {"quoteId": _pick(quote, "quoteId", "quote_id", "id"), "totalAmount": total_amount}},
            {"dimension": "qualification", "score": qualification_score, "reason": qualification_reason,
             "evidence": {"qualification": candidate.get("qualification")}},
            {"dimension": "delivery", "score": delivery_score, "reason": delivery_reason,
             "evidence": {"deliveryDays": delivery_days,
                          "expectedDeliveryDate": expected.isoformat() if expected else None}},
            {"dimension": "quality", "score": quality_score, "reason": quality_reason,
             "evidence": {"ratingTotal": _pick(candidate, "rating_total", "ratingTotal"),
                          "ratingTag": _pick(candidate, "rating_tag", "ratingTag")}},
            {"dimension": "history", "score": history_score, "reason": history_reason,
             "evidence": {"ratingTag": _pick(candidate, "rating_tag", "ratingTag")}},
            {"dimension": "risk", "score": risk_score,
             "reason": "；".join(flags) if flags else "未发现明显风险项",
             "evidence": {"flags": flags}},
        ]

        weighted_total = 0.0
        for row in dimensions:
            weight = WEIGHTS[row["dimension"]]
            row["weight"] = weight
            weighted_total += row["score"] * weight / 100.0
            all_scores.append({
                "supplier_id": supplier_id,
                "dimension": row["dimension"],
                "weight": weight,
                "score": row["score"],
                "reason": row["reason"][:1000],
                "evidence": row["evidence"],
                "rating_snapshot": {
                    "ratingTotal": _pick(candidate, "rating_total", "ratingTotal"),
                    "ratingTag": _pick(candidate, "rating_tag", "ratingTag"),
                },
            })

        for flag in flags:
            risk_flags.append({
                "supplierId": supplier_id,
                "supplierName": name,
                "level": "MEDIUM",
                "message": flag,
            })

        supplier_rows.append({
            "supplier_id": supplier_id,
            "supplier_name": name,
            "total_amount": round(total_amount, 4),
            "total_score": round(weighted_total, 2),
            "dimensions": dimensions,
        })

    supplier_rows.sort(key=lambda row: (-row["total_score"], row["total_amount"]))
    ranking: list[dict[str, Any]] = []
    for index, row in enumerate(supplier_rows, start=1):
        row["rank"] = index
        best = max(row["dimensions"], key=lambda item: item["score"] * WEIGHTS[item["dimension"]])
        worst = min(row["dimensions"], key=lambda item: item["score"] * WEIGHTS[item["dimension"]])
        ranking.append({
            "supplierId": row["supplier_id"],
            "supplierName": row["supplier_name"],
            "score": row["total_score"],
            "rank": index,
            "totalAmount": row["total_amount"],
            "reason": f"优势：{DIMENSION_NAMES[best['dimension']]}（{best['score']:.1f}）；"
                      f"短板：{DIMENSION_NAMES[worst['dimension']]}（{worst['score']:.1f}）",
        })

    top = supplier_rows[0]["total_score"] if supplier_rows else 0.0
    if not supplier_rows:
        decision, decision_text = "REJECT", "无有效报价，不建议下单"
    elif top >= 80:
        decision, decision_text = "RECOMMEND", "推荐下单"
    elif top >= 65:
        decision, decision_text = "CONDITIONAL", "有条件推荐（需人工确认风险项）"
    else:
        decision, decision_text = "REJECT", "不建议下单"

    return {
        "scores": all_scores,
        "supplier_scores": supplier_rows,
        "ranking": ranking,
        "risk_flags": risk_flags,
        "recommended_supplier_id": ranking[0]["supplierId"] if ranking else None,
        "recommended_supplier_name": ranking[0]["supplierName"] if ranking else None,
        "decision": decision,
        "decision_text": decision_text,
        "generated_at": datetime.now().isoformat(timespec="seconds"),
    }


def build_report_markdown(demand: dict[str, Any], scoring: dict[str, Any]) -> str:
    """规则版比选报告（大模型不可用时的兜底，数字全部来自评分结果）。"""
    lines: list[str] = []
    title = _pick(demand, "title") or _pick(demand, "demandNo", "demand_no") or "采购需求"
    lines.append(f"# 比选报告：{title}")
    lines.append("")
    lines.append(f"- 需求编号：{_pick(demand, 'demandNo', 'demand_no') or '-'}")
    lines.append(f"- 参评供应商：{len(scoring['ranking'])} 家")
    lines.append(f"- 结论：**{scoring['decision_text']}**")
    if scoring.get("recommended_supplier_name"):
        lines.append(f"- 推荐供应商：{scoring['recommended_supplier_name']}")
    lines.append("")
    lines.append("## 总分排名")
    lines.append("")
    lines.append("| 排名 | 供应商 | 总分 | 报价总额(元) |")
    lines.append("| --- | --- | --- | --- |")
    for row in scoring["ranking"]:
        lines.append(f"| {row['rank']} | {row['supplierName']} | {row['score']:.2f} | {row['totalAmount']:.2f} |")
    lines.append("")
    lines.append("## 分维度评分")
    for row in scoring["supplier_scores"]:
        lines.append("")
        lines.append(f"### {row['rank']}. {row['supplier_name']}（总分 {row['total_score']:.2f}）")
        lines.append("")
        lines.append("| 维度 | 权重 | 得分 | 依据 |")
        lines.append("| --- | --- | --- | --- |")
        for dimension in row["dimensions"]:
            name = DIMENSION_NAMES[dimension["dimension"]]
            lines.append(f"| {name} | {WEIGHTS[dimension['dimension']]:.0f} | "
                         f"{dimension['score']:.1f} | {dimension['reason']} |")
    if scoring["risk_flags"]:
        lines.append("")
        lines.append("## 风险提示")
        for flag in scoring["risk_flags"]:
            lines.append(f"- {flag['supplierName']}：{flag['message']}")
    lines.append("")
    lines.append("> 金额、总分、排名均由系统按固定权重计算，大模型只负责文字描述。")
    return "\n".join(lines)
