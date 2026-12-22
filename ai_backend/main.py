import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from config.database import close_db, init_db
from config.settings import settings
from graphs import evaluation_graph
from routers import assistant_router, demand_router, evaluation_router, kb_router
from utils.response import fail, ok

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s %(message)s")
logger = logging.getLogger(__name__)


@asynccontextmanager
async def lifespan(app: FastAPI):
    await init_db()
    await evaluation_graph.init_graph()
    logger.info("pgvector 初始化完成，LLM 启用=%s，向量化启用=%s", settings.llm_enabled, settings.embedding_enabled)
    yield
    await evaluation_graph.close_graph()
    await close_db()


app = FastAPI(title=settings.app_name, version="0.1.0", lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.middleware("http")
async def verify_internal_key(request: Request, call_next):
    """AI 服务只给 Java 内部调用：/api/ai/** 必须带正确 X-Internal-Key。"""
    if request.url.path.startswith("/api/ai"):
        if request.headers.get("X-Internal-Key") != settings.internal_key:
            return JSONResponse(status_code=401, content=fail("内部密钥校验失败", code=401))
    return await call_next(request)


@app.exception_handler(Exception)
async def unhandled_exception_handler(request: Request, exc: Exception):
    logger.exception("未处理异常：%s %s", request.method, request.url.path)
    return JSONResponse(status_code=500, content=fail(str(exc) or "AI 服务内部错误"))


@app.get("/")
async def root():
    return ok({
        "service": settings.app_name,
        "status": "UP",
        "llm_enabled": settings.llm_enabled,
        "embedding_enabled": settings.embedding_enabled,
        "embedding_dim": settings.embedding_dim,
    })


app.include_router(demand_router.router, prefix="/api/ai")
app.include_router(kb_router.router, prefix="/api/ai")
app.include_router(evaluation_router.router, prefix="/api/ai")
app.include_router(assistant_router.router, prefix="/api/ai")
