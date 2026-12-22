"""检索块切分：约 512 字一块、80 字重叠（与 docs 2.11 一致）。"""
from typing import Any

from schemas.kb import ChunkInput

CHUNK_SIZE = 512
CHUNK_OVERLAP = 80

QUAL_TYPE_LABELS = {
    "BUSINESS_LICENSE": "营业执照",
    "ISO9001": "ISO9001 质量体系认证",
    "ISO14001": "ISO14001 环境体系认证",
    "PRODUCTION_LICENSE": "生产许可证",
    "OTHER": "其他资质",
}


def split_text(text: str, size: int = CHUNK_SIZE, overlap: int = CHUNK_OVERLAP) -> list[str]:
    text = (text or "").strip()
    if not text:
        return []
    if len(text) <= size:
        return [text]
    chunks: list[str] = []
    start = 0
    while start < len(text):
        end = min(start + size, len(text))
        chunks.append(text[start:end])
        if end >= len(text):
            break
        start = end - overlap
    return chunks


def _profile_text(profile: dict[str, Any], products: list[dict[str, Any]]) -> str:
    parts = [
        f"供应商名称：{profile.get('name') or '未命名'}（编码 {profile.get('code') or '-'}）",
        f"企业规模：{profile.get('scale') or '未填写'}",
        f"所在地区：{profile.get('region') or '未填写'}",
        f"详细地址：{profile.get('address') or '未填写'}",
        f"联系人：{profile.get('contact_name') or '-'}",
        f"当前评级：{profile.get('rating_total') if profile.get('rating_total') is not None else '暂无'}，标签 {profile.get('rating_tag') or 'NEW'}",
    ]
    names = [p.get("material_name") for p in products if p.get("material_name")]
    if names:
        parts.append("可供物料：" + "、".join(dict.fromkeys(names)))
    return "；".join(parts) + "。"


def _product_text(product: dict[str, Any]) -> str:
    parts = [
        f"可供物料：{product.get('material_name') or '未命名'}",
        f"所属品类：{product.get('category_name') or product.get('category_code') or '未分类'}",
        f"规格：{product.get('spec') or '未填写'}",
        f"工艺能力：{product.get('craft') or '未填写'}",
        f"产能：{product.get('capacity') or '未填写'}",
        f"最小起订量：{product.get('moq') if product.get('moq') is not None else '未填写'} {product.get('unit') or ''}",
        f"参考单价：{product.get('ref_price') if product.get('ref_price') is not None else '未填写'}",
        f"供货周期：{product.get('lead_time_days') if product.get('lead_time_days') is not None else '未填写'} 天",
    ]
    return "；".join(parts) + "。"


def _qualification_text(qualification: dict[str, Any]) -> str:
    label = QUAL_TYPE_LABELS.get(qualification.get("qual_type") or "", qualification.get("qual_type") or "资质")
    parts = [
        f"资质类型：{label}",
        f"证书编号：{qualification.get('cert_no') or '未填写'}",
        f"发证机构：{qualification.get('issuer') or '未填写'}",
        f"有效期：{qualification.get('valid_from') or '-'} 至 {qualification.get('valid_until') or '-'}",
        f"核验状态：{qualification.get('verify_status') or 'PENDING'}",
    ]
    text = "；".join(parts) + "。"
    extra = qualification.get("text")
    if extra:
        text += " 资料正文：" + str(extra)
    return text


def build_supplier_chunks(supplier_id: int, profile: dict[str, Any],
                          products: list[dict[str, Any]],
                          qualifications: list[dict[str, Any]]) -> list[ChunkInput]:
    chunks: list[ChunkInput] = []
    region = profile.get("region")
    profile_meta = {
        "region": region,
        "rating_tag": profile.get("rating_tag"),
    }
    for index, piece in enumerate(split_text(_profile_text(profile, products))):
        chunks.append(ChunkInput(
            source_type="PROFILE",
            source_id=supplier_id,
            chunk_index=index,
            chunk_text=piece,
            meta={**profile_meta, "source_id": supplier_id},
        ))

    for product in products:
        product_id = int(product.get("id") or 0)
        meta = {
            "category_code": product.get("category_code"),
            "category_name": product.get("category_name"),
            "material_name": product.get("material_name"),
            "spec": product.get("spec"),
            "region": region,
        }
        for index, piece in enumerate(split_text(_product_text(product))):
            chunks.append(ChunkInput(
                source_type="PRODUCT",
                source_id=product_id,
                chunk_index=index,
                chunk_text=piece,
                meta={**meta, "source_id": product_id},
            ))

    for qualification in qualifications:
        qualification_id = int(qualification.get("id") or 0)
        meta = {
            "qual_type": qualification.get("qual_type"),
            "valid_until": qualification.get("valid_until"),
            "region": region,
        }
        for index, piece in enumerate(split_text(_qualification_text(qualification))):
            chunks.append(ChunkInput(
                source_type="QUALIFICATION",
                source_id=qualification_id,
                chunk_index=index,
                chunk_text=piece,
                meta={**meta, "source_id": qualification_id},
            ))
    return chunks
