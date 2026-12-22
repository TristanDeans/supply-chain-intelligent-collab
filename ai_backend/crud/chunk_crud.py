from typing import Any

from sqlalchemy import delete, func, select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncSession

from models.supplier_chunk import SupplierChunk
from schemas.kb import ChunkInput
from services.embedding_service import embed_texts


async def replace_supplier_chunks(db: AsyncSession, supplier_id: int, chunks: list[ChunkInput]) -> int:
    """整家覆盖写：先删该供应商旧块，再写入新块（向量由本服务生成）。"""
    await db.execute(delete(SupplierChunk).where(SupplierChunk.supplier_id == supplier_id))
    if not chunks:
        await db.commit()
        return 0
    vectors = await embed_texts([chunk.chunk_text for chunk in chunks])
    rows = []
    for chunk, vector in zip(chunks, vectors):
        rows.append({
            "supplier_id": supplier_id,
            "source_type": chunk.source_type,
            "source_id": chunk.source_id,
            "chunk_index": chunk.chunk_index,
            "chunk_text": chunk.chunk_text,
            "meta": chunk.meta or {},
            "embedding": vector,
        })
    statement = insert(SupplierChunk).values(rows)
    statement = statement.on_conflict_do_update(
        index_elements=["supplier_id", "source_type", "source_id", "chunk_index"],
        set_={
            "chunk_text": statement.excluded.chunk_text,
            "meta": statement.excluded.meta,
            "embedding": statement.excluded.embedding,
        },
    )
    await db.execute(statement)
    await db.commit()
    return len(rows)


async def delete_supplier_chunks(db: AsyncSession, supplier_id: int) -> int:
    result = await db.execute(delete(SupplierChunk).where(SupplierChunk.supplier_id == supplier_id))
    await db.commit()
    return result.rowcount or 0


async def search_chunks(db: AsyncSession, query: str, top_k: int = 8,
                        category_code: str | None = None,
                        supplier_ids: list[int] | None = None) -> list[dict[str, Any]]:
    vectors = await embed_texts([query])
    if not vectors:
        return []
    distance = SupplierChunk.embedding.cosine_distance(vectors[0]).label("distance")
    statement = select(SupplierChunk, distance).order_by(distance).limit(top_k)
    if category_code:
        statement = statement.where(SupplierChunk.meta["category_code"].astext == category_code)
    if supplier_ids:
        statement = statement.where(SupplierChunk.supplier_id.in_(supplier_ids))
    rows = (await db.execute(statement)).all()
    hits: list[dict[str, Any]] = []
    for chunk, dist in rows:
        hits.append({
            "supplier_id": chunk.supplier_id,
            "source_type": chunk.source_type,
            "source_id": chunk.source_id,
            "chunk_index": chunk.chunk_index,
            "chunk_text": chunk.chunk_text,
            "meta": chunk.meta or {},
            "score": round(1.0 - float(dist), 6),
        })
    return hits


async def chunk_stats(db: AsyncSession) -> dict[str, Any]:
    total = (await db.execute(select(func.count(SupplierChunk.id)))).scalar_one()
    suppliers = (await db.execute(select(func.count(func.distinct(SupplierChunk.supplier_id))))).scalar_one()
    by_type = (await db.execute(
        select(SupplierChunk.source_type, func.count(SupplierChunk.id)).group_by(SupplierChunk.source_type)
    )).all()
    return {
        "total_chunks": int(total),
        "supplier_count": int(suppliers),
        "by_source_type": {row[0]: int(row[1]) for row in by_type},
    }
