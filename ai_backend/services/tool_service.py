import logging
from typing import Any

import httpx

from config.settings import settings

logger = logging.getLogger(__name__)


def _headers() -> dict[str, str]:
    return {"X-Internal-Key": settings.internal_key}


def _url(path: str) -> str:
    return settings.auth_base_url.rstrip("/") + path


async def _request(method: str, path: str, *, params: dict[str, Any] | None = None,
                   payload: Any = None) -> Any:
    """调 Java 内部接口：成功返回 resultObj，失败抛异常（调用方决定是否退化）。"""
    async with httpx.AsyncClient(timeout=30) as client:
        response = await client.request(
            method, _url(path), params=params, json=payload, headers=_headers()
        )
        response.raise_for_status()
        body = response.json()
    if not body.get("success"):
        raise RuntimeError(body.get("message") or f"Java 内部接口失败：{path}")
    return body.get("resultObj")


async def fetch_candidates(category_codes: list[str], keyword: str | None, limit: int) -> list[dict[str, Any]]:
    """调 Java 内部接口取结构化候选（启用状态的供应商 + 产品目录 + 资质）。"""
    params: dict[str, Any] = {"limit": limit}
    if category_codes:
        params["categoryCodes"] = ",".join(category_codes)
    if keyword:
        params["keyword"] = keyword
    try:
        async with httpx.AsyncClient(timeout=20) as client:
            response = await client.get(
                settings.auth_base_url.rstrip("/") + "/internal/suppliers/candidates",
                params=params,
                headers={"X-Internal-Key": settings.internal_key},
            )
            response.raise_for_status()
            payload = response.json()
    except Exception as exc:
        logger.warning("读取 Java 候选供应商失败，退化为纯向量检索：%s", exc)
        return []
    if not payload.get("success"):
        logger.warning("Java 候选接口返回失败：%s", payload.get("message"))
        return []
    return payload.get("resultObj") or []


async def fetch_demand(demand_id: int) -> dict[str, Any]:
    """需求详情（含明细与物料品类编码），AI 不直连 MySQL。"""
    return await _request("GET", f"/internal/demands/{demand_id}") or {}


async def fetch_supplier_candidates(category_codes: list[str], keyword: str | None, limit: int) -> list[dict[str, Any]]:
    """候选供应商：结构化过滤结果，含产品目录与资质。"""
    data = await _request(
        "GET",
        "/internal/suppliers/candidates",
        params={"categoryCodes": ",".join(category_codes), "keyword": keyword or "", "limit": limit},
    )
    return data or []


async def create_inquiry(demand_id: int, supplier_ids: list[int], deadline_hours: int) -> dict[str, Any]:
    """让 Java 创建询价单并触发发信，返回 inquiryId。"""
    return await _request("POST", "/internal/inquiries", payload={
        "demandId": demand_id,
        "supplierIds": supplier_ids,
        "deadlineHours": deadline_hours,
    }) or {}


async def fetch_quotes(inquiry_id: int) -> list[dict[str, Any]]:
    """取某询价单每家供应商的最新一版报价（含明细）。"""
    return await _request("GET", f"/internal/inquiries/{inquiry_id}/quotes") or []


async def write_agent_log(run_id: int, agent_name: str, status: str,
                          input_summary: str | None = None, output_summary: str | None = None,
                          duration_ms: int | None = None, error_msg: str | None = None) -> None:
    """回写一个节点的执行日志；失败只告警，不影响评估主流程。"""
    try:
        await _request("POST", f"/internal/evaluations/{run_id}/logs", payload={
            "agentName": agent_name,
            "status": status,
            "inputSummary": (input_summary or "")[:2000],
            "outputSummary": (output_summary or "")[:2000],
            "durationMs": duration_ms,
            "errorMsg": (error_msg or "")[:1000] or None,
        })
    except Exception as exc:  # 日志失败不该让评估挂掉
        logger.warning("回写评估日志失败 run=%s agent=%s：%s", run_id, agent_name, exc)


async def save_result(run_id: int, payload: dict[str, Any]) -> None:
    """回写评分明细与比选结论（Java 落库 evaluation_score / evaluation_result）。"""
    await _request("POST", f"/internal/evaluations/{run_id}/result", payload=payload)


async def create_po_draft(run_id: int, supplier_id: int | None = None) -> dict[str, Any]:
    """按评估结论生成采购订单草稿（幂等：已存在则返回原单）。
    supplier_id 非空表示人工指定了推荐供应商以外的成交供应商。"""
    payload: dict[str, Any] = {}
    if supplier_id is not None:
        payload["supplierId"] = supplier_id
    return await _request("POST", f"/internal/evaluations/{run_id}/po-draft", payload=payload) or {}
