import json
import logging
import re
from typing import Any

from openai import AsyncOpenAI

from config.settings import settings

logger = logging.getLogger(__name__)

_client: AsyncOpenAI | None = None

SYSTEM_PROMPT = """你是制造企业采购需求解析助手。把采购员写的自然语言需求拆成结构化明细。
只输出 JSON，不要输出解释文字，格式：
{"items":[{"materialName":"物料名称","spec":"规格","quantity":数量,"unit":"单位","targetPrice":目标单价或null,"expectedDeliveryDate":"YYYY-MM-DD 或 null"}],
 "needClarification":是否需要澄清,"questions":["需要采购员确认的问题"],"summary":"一句话概括"}
规则：
1. 物料、数量、单位必须来自原文，不要臆造；原文没写数量就无法拆明细，needClarification 置 true 并提问。
2. 日期换算成具体日期，无法换算则填 null。
3. 金额只在原文明确出现时填写，否则 null。
4. 单位统一用 个/件/套/台/吨/米/千克 等中文单位。"""


def _get_client() -> AsyncOpenAI:
    global _client
    if _client is None:
        _client = AsyncOpenAI(
            api_key=settings.llm_api_key,
            base_url=settings.llm_base_url,
            timeout=90,
            max_retries=1,
        )
    return _client


def _extract_json(text: str) -> dict[str, Any]:
    """模型偶尔会包 ```json 代码块或前后加话，这里做容错抽取。"""
    if not text:
        raise ValueError("模型返回为空")
    cleaned = text.strip()
    if cleaned.startswith("```"):
        cleaned = re.sub(r"^```[a-zA-Z]*\s*", "", cleaned)
        cleaned = re.sub(r"\s*```$", "", cleaned)
    try:
        return json.loads(cleaned)
    except json.JSONDecodeError:
        start = cleaned.find("{")
        end = cleaned.rfind("}")
        if start >= 0 and end > start:
            return json.loads(cleaned[start:end + 1])
        raise


async def chat_json(system_prompt: str, user_prompt: str, temperature: float | None = None) -> dict[str, Any]:
    """调用大模型并返回 JSON 对象。"""
    client = _get_client()
    response = await client.chat.completions.create(
        model=settings.llm_model,
        temperature=settings.llm_temperature if temperature is None else temperature,
        response_format={"type": "json_object"},
        messages=[
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": user_prompt},
        ],
    )
    content = response.choices[0].message.content or ""
    return _extract_json(content)


async def chat_completion(messages: list[dict[str, Any]], tools: list[dict[str, Any]] | None = None,
                          tool_choice: str | None = None, temperature: float | None = None):
    """OpenAI 兼容的 Chat Completions（支持 function calling），返回 assistant message。"""
    client = _get_client()
    kwargs: dict[str, Any] = {
        "model": settings.llm_model,
        "temperature": settings.llm_temperature if temperature is None else temperature,
        "messages": messages,
    }
    if tools:
        kwargs["tools"] = tools
    if tool_choice:
        kwargs["tool_choice"] = tool_choice
    response = await client.chat.completions.create(**kwargs)
    return response.choices[0].message


async def stream_chat_completion(messages: list[dict[str, Any]], tools: list[dict[str, Any]] | None = None,
                                 tool_choice: str | None = None, temperature: float | None = None):
    """流式 Chat Completions：逐块产出 OpenAI 兼容 chunk（content 增量 / tool_calls 增量）。"""
    client = _get_client()
    kwargs: dict[str, Any] = {
        "model": settings.llm_model,
        "temperature": settings.llm_temperature if temperature is None else temperature,
        "messages": messages,
        "stream": True,
    }
    if tools:
        kwargs["tools"] = tools
    if tool_choice:
        kwargs["tool_choice"] = tool_choice
    stream = await client.chat.completions.create(**kwargs)
    async for chunk in stream:
        yield chunk


def mock_demand_parse(raw_text: str) -> dict[str, Any]:
    """无 key / MOCK_LLM=true 时的演示解析：只做规则抽取，保证链路可跑通。"""
    text = raw_text or ""
    match = re.search(r"(\d+(?:\.\d+)?)\s*(个|件|套|台|吨|米|千克|公斤|箱|卷|根|块)", text)
    quantity = float(match.group(1)) if match else 100.0
    unit = match.group(2) if match else "个"
    spec_match = re.search(r"([A-Za-z]{0,3}\d{1,4}(?:[×x*]\d{1,4})?)", text)
    name = text.strip()[:30] or "未命名物料"
    return {
        "items": [
            {
                "materialName": name,
                "spec": spec_match.group(1) if spec_match else None,
                "quantity": quantity,
                "unit": unit,
                "targetPrice": None,
                "expectedDeliveryDate": None,
            }
        ],
        "needClarification": False,
        "questions": [],
        "summary": "演示模式：按原文关键字抽取出的明细，请人工确认。",
    }
