from fastapi import APIRouter, Depends
from sqlalchemy.ext.asyncio import AsyncSession

from config.database import get_db
from crud import chunk_crud
from schemas.kb import CandidateRequest, ChunkSearchRequest, SupplierChunksRequest, SupplierSyncRequest
from services import candidate_service, chunking_service
from utils.response import ok

router = APIRouter(tags=["供应商知识库"])


@router.post("/kb/suppliers/{supplier_id}/chunks")
async def replace_chunks(supplier_id: int, payload: SupplierChunksRequest,
                         db: AsyncSession = Depends(get_db)):
    """整家覆盖写入检索块（供应商新增/变更时由 Java 侧触发）。"""
    count = await chunk_crud.replace_supplier_chunks(db, supplier_id, payload.chunks)
    return ok({"supplier_id": supplier_id, "chunks": count})


@router.post("/kb/suppliers/{supplier_id}/sync")
async def sync_supplier(supplier_id: int, payload: SupplierSyncRequest,
                        db: AsyncSession = Depends(get_db)):
    """Java 推送供应商原始资料，本服务负责切块（512/80）+ 向量化 + 整家覆盖。"""
    chunks = chunking_service.build_supplier_chunks(
        supplier_id, payload.profile, payload.products, payload.qualifications
    )
    count = await chunk_crud.replace_supplier_chunks(db, supplier_id, chunks)
    return ok({"supplier_id": supplier_id, "chunks": count})


@router.delete("/kb/suppliers/{supplier_id}")
async def delete_chunks(supplier_id: int, db: AsyncSession = Depends(get_db)):
    count = await chunk_crud.delete_supplier_chunks(db, supplier_id)
    return ok({"supplier_id": supplier_id, "deleted": count})


@router.post("/kb/search")
async def search(payload: ChunkSearchRequest, db: AsyncSession = Depends(get_db)):
    hits = await chunk_crud.search_chunks(
        db,
        query=payload.query,
        top_k=payload.top_k,
        category_code=payload.category_code,
        supplier_ids=payload.supplier_ids,
    )
    return ok({"hits": hits, "count": len(hits)})


@router.post("/kb/candidates")
async def candidates(payload: CandidateRequest, db: AsyncSession = Depends(get_db)):
    """候选供应商检索：Java 结构化过滤 + pgvector 语义检索 + 资质有效性校验。"""
    return ok(await candidate_service.find_candidates(db, payload))


@router.get("/kb/stats")
async def stats(db: AsyncSession = Depends(get_db)):
    return ok(await chunk_crud.chunk_stats(db))
