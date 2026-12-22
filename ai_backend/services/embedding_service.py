import hashlib
import math
import random

from openai import AsyncOpenAI

from config.settings import settings

_client: AsyncOpenAI | None = None

BATCH_SIZE = 16


def _get_client() -> AsyncOpenAI:
    global _client
    if _client is None:
        _client = AsyncOpenAI(
            api_key=settings.embedding_api_key,
            base_url=settings.embedding_base_url,
            timeout=60,
            max_retries=1,
        )
    return _client


def mock_vector(text: str) -> list[float]:
    """确定性哈希向量：同一个文本永远得到同一向量，离线也能演示检索。"""
    seed = int(hashlib.sha256(text.encode("utf-8")).hexdigest()[:16], 16)
    rng = random.Random(seed)
    values = [rng.uniform(-1, 1) for _ in range(settings.embedding_dim)]
    norm = math.sqrt(sum(v * v for v in values)) or 1.0
    return [v / norm for v in values]


async def embed_texts(texts: list[str]) -> list[list[float]]:
    """批量向量化；未配置 embedding key 时走确定性哈希向量。"""
    if not texts:
        return []
    if not settings.embedding_enabled:
        return [mock_vector(text) for text in texts]

    client = _get_client()
    vectors: list[list[float]] = []
    for start in range(0, len(texts), BATCH_SIZE):
        batch = texts[start:start + BATCH_SIZE]
        response = await client.embeddings.create(model=settings.embedding_model, input=batch)
        ordered = sorted(response.data, key=lambda item: item.index)
        vectors.extend([item.embedding for item in ordered])
    return vectors
