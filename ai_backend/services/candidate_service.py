import logging
from datetime import date
from typing import Any

from sqlalchemy.ext.asyncio import AsyncSession

from crud import chunk_crud
from schemas.kb import CandidateRequest
from services import tool_service

logger = logging.getLogger(__name__)


def _parse_date(value: Any) -> date | None:
    if not value:
        return None
    try:
        return date.fromisoformat(str(value)[:10])
    except ValueError:
        return None


def _pick(data: dict[str, Any], *keys: str) -> Any:
    """Java 侧可能是 camelCase（实体直接序列化）也可能是 snake_case（显式 Map）。"""
    for key in keys:
        if key in data and data[key] is not None:
            return data[key]
    return None


def evaluate_qualifications(qualifications: list[dict[str, Any]]) -> dict[str, Any]:
    """资质有效性检查：营业执照必须存在且所有证书不能过期。"""
    today = date.today()
    missing: list[str] = []
    expired: list[str] = []
    has_license = False
    for qualification in qualifications:
        qual_type = _pick(qualification, "qual_type", "qualType") or "OTHER"
        if qual_type == "BUSINESS_LICENSE":
            has_license = True
        valid_until = _parse_date(_pick(qualification, "valid_until", "validUntil"))
        if valid_until and valid_until < today:
            expired.append(f"{qual_type}（{valid_until.isoformat()} 到期）")
    if not has_license:
        missing.append("BUSINESS_LICENSE 营业执照")
    return {
        "ok": has_license and not expired,
        "missing": missing,
        "expired": expired,
        "checked_at": today.isoformat(),
    }


async def find_candidates(db: AsyncSession, request: CandidateRequest) -> dict[str, Any]:
    suppliers = await tool_service.fetch_candidates(
        request.category_codes, request.keyword, request.candidate_limit
    )
    supplier_ids = [int(item["id"]) for item in suppliers if item.get("id")]
    hits = await chunk_crud.search_chunks(
        db,
        query=request.demand_text,
        top_k=request.chunk_top_k,
        supplier_ids=supplier_ids or None,
    )

    grouped: dict[int, list[dict[str, Any]]] = {}
    for hit in hits:
        grouped.setdefault(int(hit["supplier_id"]), []).append(hit)

    by_id = {int(item["id"]): item for item in suppliers if item.get("id")}
    results: list[dict[str, Any]] = []

    def build(supplier_id: int, supplier: dict[str, Any] | None, matched: list[dict[str, Any]]) -> dict[str, Any]:
        qualification = evaluate_qualifications((supplier or {}).get("qualifications") or [])
        top_score = matched[0]["score"] if matched else 0.0
        reason_parts = []
        if matched:
            reason_parts.append(f"知识库命中 {len(matched)} 段资料（最高相关度 {top_score:.2f}）")
        if qualification["ok"]:
            reason_parts.append("资质齐全且在有效期")
        else:
            if qualification["missing"]:
                reason_parts.append("缺少" + "、".join(qualification["missing"]))
            if qualification["expired"]:
                reason_parts.append("存在过期资质：" + "、".join(qualification["expired"]))
        return {
            "supplier_id": supplier_id,
            "code": (supplier or {}).get("code"),
            "name": (supplier or {}).get("name") or f"供应商 {supplier_id}",
            "rating_total": _pick(supplier or {}, "ratingTotal", "rating_total"),
            "rating_tag": _pick(supplier or {}, "ratingTag", "rating_tag"),
            "region": (supplier or {}).get("region"),
            "score": round(float(top_score), 4),
            "qualification": qualification,
            "certificates": [
                _pick(qual, "qual_type", "qualType") for qual in ((supplier or {}).get("qualifications") or [])
            ],
            "matched": [
                {
                    "source_type": hit["source_type"],
                    "source_id": hit["source_id"],
                    "chunk_text": hit["chunk_text"],
                    "score": hit["score"],
                }
                for hit in matched[: max(1, request.evidence_per_supplier)]
            ],
            "reason": "；".join(reason_parts) or "结构化条件匹配",
        }

    for supplier_id, supplier in by_id.items():
        matched = sorted(grouped.get(supplier_id, []), key=lambda item: -item["score"])
        if not matched:
            # 结构化命中但语义无证据：保留候选但排在后面，交给评估环节判断
            results.append(build(supplier_id, supplier, []))
            continue
        results.append(build(supplier_id, supplier, matched))

    # Java 不可用时退化为纯向量结果
    if not by_id:
        for supplier_id, matched in grouped.items():
            results.append(build(supplier_id, None, sorted(matched, key=lambda item: -item["score"])))

    results.sort(key=lambda item: (-item["score"], -(float(item.get("rating_total") or 0))))
    return {
        "candidates": results,
        "structured_count": len(by_id),
        "hit_supplier_count": len(grouped),
        "source": "java+pgvector" if by_id else "pgvector-only",
    }
