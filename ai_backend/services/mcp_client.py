"""链枢 AI 服务的内置 MCP 客户端（Streamable HTTP / JSON-RPC 2.0，无状态 JSON 响应）。

AI 服务不直连 MySQL：通用助手只通过 MCP 的 tools/list / tools/call 调 Java 侧只读业务工具，
并透传当前操作人 ID，由 Java 做与页面一致的 RBAC 权限校验。
"""

from __future__ import annotations

import itertools
import logging
from typing import Any

import httpx

from config.settings import settings

logger = logging.getLogger(__name__)

MCP_PROTOCOL_VERSION = "2025-03-26"


class McpError(RuntimeError):
    """MCP 传输、协议或工具执行错误。"""


class McpClient:
    def __init__(self, operator_id: int | str | None = None, timeout: float = 30.0):
        self.url = settings.auth_base_url.rstrip("/") + "/internal/mcp"
        self.operator_id = operator_id
        self.timeout = timeout
        self._ids = itertools.count(1)
        self._initialized = False

    def _headers(self) -> dict[str, str]:
        headers = {
            "Content-Type": "application/json",
            "Accept": "application/json, text/event-stream",
            "X-Internal-Key": settings.internal_key,
        }
        if self.operator_id is not None and str(self.operator_id).strip():
            headers["X-Operator-Id"] = str(self.operator_id).strip()
        return headers

    async def _rpc(self, method: str, params: dict[str, Any] | None = None) -> Any:
        request_id = next(self._ids)
        payload: dict[str, Any] = {"jsonrpc": "2.0", "id": request_id, "method": method}
        if params is not None:
            payload["params"] = params
        try:
            async with httpx.AsyncClient(timeout=self.timeout) as client:
                response = await client.post(self.url, json=payload, headers=self._headers())
                response.raise_for_status()
                body = response.json()
        except httpx.HTTPStatusError as exc:
            raise McpError(f"MCP 服务返回 HTTP {exc.response.status_code}") from exc
        except Exception as exc:
            raise McpError(f"无法连接 Java MCP 服务：{exc}") from exc
        if not isinstance(body, dict) or body.get("jsonrpc") != "2.0":
            raise McpError("MCP 服务返回了无效的 JSON-RPC 响应")
        if body.get("id") != request_id:
            raise McpError("MCP 响应 id 与请求不匹配")
        if body.get("error"):
            error = body["error"] or {}
            raise McpError(f"MCP 错误 {error.get('code')}: {error.get('message')}")
        return body.get("result")

    async def _notify(self, method: str, params: dict[str, Any] | None = None) -> None:
        payload: dict[str, Any] = {"jsonrpc": "2.0", "method": method}
        if params is not None:
            payload["params"] = params
        try:
            async with httpx.AsyncClient(timeout=self.timeout) as client:
                response = await client.post(self.url, json=payload, headers=self._headers())
                response.raise_for_status()
        except Exception as exc:
            raise McpError(f"MCP 通知发送失败：{exc}") from exc

    async def initialize(self) -> dict[str, Any]:
        if self._initialized:
            return {"protocolVersion": MCP_PROTOCOL_VERSION}
        result = await self._rpc("initialize", {
            "protocolVersion": MCP_PROTOCOL_VERSION,
            "capabilities": {},
            "clientInfo": {"name": "linkshu-ai-assistant", "version": "1.0.0"},
        })
        if not isinstance(result, dict) or "capabilities" not in result:
            raise McpError("MCP initialize 响应缺少 capabilities")
        await self._notify("notifications/initialized")
        self._initialized = True
        logger.info("MCP initialized: server=%s protocol=%s", (result.get("serverInfo") or {}).get("name"), result.get("protocolVersion"))
        return result

    async def list_tools(self) -> list[dict[str, Any]]:
        await self.initialize()
        result = await self._rpc("tools/list", {})
        tools = (result or {}).get("tools")
        if not isinstance(tools, list):
            raise McpError("MCP tools/list 响应格式错误")
        return tools

    async def call_tool(self, name: str, arguments: dict[str, Any] | None = None) -> str:
        await self.initialize()
        result = await self._rpc("tools/call", {"name": name, "arguments": arguments or {}})
        if not isinstance(result, dict):
            raise McpError("MCP tools/call 响应格式错误")
        texts: list[str] = []
        for item in result.get("content") or []:
            if isinstance(item, dict) and item.get("type") == "text":
                texts.append(str(item.get("text") or ""))
        text = "\n".join(part for part in texts if part)
        if result.get("isError"):
            raise McpError(text or f"工具 {name} 执行失败")
        return text
