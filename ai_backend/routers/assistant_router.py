import json
import logging

from fastapi import APIRouter, Header
from fastapi.responses import StreamingResponse

from schemas.assistant import AssistantChatRequest
from services import assistant_service
from utils.response import fail, ok

logger = logging.getLogger(__name__)

router = APIRouter(tags=["AI 助手通用问答"])


@router.post("/assistant/chat")
async def assistant_chat(payload: AssistantChatRequest, x_operator_id: str | None = Header(default=None, alias="X-Operator-Id")):
    """通用助手：先路由采购/问答意图；问答由 LLM 通过 MCP 工具读取 Java 实时业务数据。"""
    try:
        result = await assistant_service.chat(
            payload.message,
            [turn.model_dump() for turn in payload.history],
            x_operator_id,
        )
        tools = [item.get("tool") for item in result.get("toolsUsed") or [] if item.get("ok")]
        logger.info("assistant action=%s mode=%s operator=%s tools=%s",
                    result.get("action"), result.get("mode"), x_operator_id, tools)
        return ok(result)
    except ValueError as exc:
        return fail(str(exc), code=400)
    except Exception as exc:
        logger.exception("AI 助手处理失败")
        return fail(str(exc) or "AI 助手处理失败", code=500)


@router.post("/assistant/chat/stream")
async def assistant_chat_stream(payload: AssistantChatRequest,
                                x_operator_id: str | None = Header(default=None, alias="X-Operator-Id")):
    """SSE 流式问答：meta →（tool）→ delta* → done；异常发送 error 事件。"""
    history = [turn.model_dump() for turn in payload.history]

    async def event_stream():
        try:
            async for item in assistant_service.stream_chat(payload.message, history, x_operator_id):
                data = json.dumps(item.get("data") or {}, ensure_ascii=False)
                yield f"event: {item.get('event')}\ndata: {data}\n\n"
        except ValueError as exc:
            err = json.dumps({"message": str(exc)}, ensure_ascii=False)
            yield f"event: error\ndata: {err}\n\n"
        except Exception:
            logger.exception("AI 助手流式输出失败")
            err = json.dumps({"message": "AI 助手流式输出异常，请稍后再试。"}, ensure_ascii=False)
            yield f"event: error\ndata: {err}\n\n"

    return StreamingResponse(
        event_stream(),
        media_type="text/event-stream; charset=utf-8",
        headers={"Cache-Control": "no-cache", "Connection": "keep-alive", "X-Accel-Buffering": "no"},
    )
