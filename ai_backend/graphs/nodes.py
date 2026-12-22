import logging
import time
from typing import Any

from config.database import SessionLocal
from config.settings import settings
from graphs.state import EvaluationState
from schemas.demand import DemandParseRequest
from schemas.kb import CandidateRequest
from services import candidate_service, demand_service, llm_service, scoring_service, tool_service

logger = logging.getLogger(__name__)

REPORT_SYSTEM_PROMPT = """你是制造业采购比选报告撰写助手。
只能使用给定的评分、金额、排名和风险信息，严禁编造新数字或新供应商。
输出 JSON：{"report_md":"Markdown 报告"}，报告结构固定为：结论、排名表、分维度要点、风险提示、建议动作。
文字简洁，不要营销话术，不要重复表格里已有的每个数字。"""


def _pick(data: dict[str, Any] | None, *keys: str) -> Any:
    if not data:
        return None
    for key in keys:
        if key in data and data[key] is not None:
            return data[key]
    return None


def _demand_text(demand: dict[str, Any]) -> str:
    parts: list[str] = []
    title = _pick(demand, "title")
    if title:
        parts.append(str(title))
    raw_text = _pick(demand, "rawText", "raw_text")
    if raw_text:
        parts.append(str(raw_text))
    for item in demand.get("items") or []:
        name = _pick(item, "materialName", "material_name") or ""
        spec = _pick(item, "spec") or ""
        quantity = _pick(item, "quantity") or ""
        unit = _pick(item, "unit") or ""
        parts.append(f"{name} {spec} {quantity}{unit}".strip())
    return "\n".join(part for part in parts if part)


def _duration_ms(started: float) -> int:
    return int((time.perf_counter() - started) * 1000)


async def parse_demand_node(state: EvaluationState) -> dict[str, Any]:
    """节点1：读取需求原文与明细，缺明细时调大模型兜底解析。"""
    started = time.perf_counter()
    run_id = state["run_id"]
    demand = await tool_service.fetch_demand(state["demand_id"])
    items = demand.get("items") or []
    raw_text = _pick(demand, "rawText", "raw_text") or ""
    source = "existing"

    if not items and raw_text.strip():
        parsed = await demand_service.parse_demand(DemandParseRequest(
            demand_id=state["demand_id"],
            title=_pick(demand, "title"),
            raw_text=raw_text,
            delivery_address=_pick(demand, "deliveryAddress", "delivery_address"),
            expected_delivery_date=str(_pick(demand, "expectedDeliveryDate", "expected_delivery_date") or "") or None,
        ))
        items = parsed.get("items") or []
        source = parsed.get("source") or "llm"

    demand["items"] = items
    category_codes: list[str] = []
    for item in items:
        code = _pick(item, "categoryCode", "category_code")
        if code and code not in category_codes:
            category_codes.append(code)
    keyword = _pick(items[0], "materialName", "material_name") if items else None

    status = "RUNNING" if items else "NEED_MANUAL"
    error = None if items else "需求缺少可用的物料明细，请先人工补充明细再评估"

    await tool_service.write_agent_log(
        run_id, "parse_demand", "SUCCESS" if items else "SKIPPED",
        input_summary=f"需求 {demand.get('demandNo') or state['demand_id']} 原文长度 {len(raw_text)}",
        output_summary=f"明细 {len(items)} 行，品类 {','.join(category_codes) or '未识别'}，来源 {source}",
        duration_ms=_duration_ms(started),
        error_msg=error,
    )
    return {
        "demand": demand,
        "demand_text": _demand_text(demand),
        "category_codes": category_codes,
        "keyword": keyword,
        "status": status,
        "error": error or "",
    }


def route_after_parse(state: EvaluationState) -> str:
    return "continue" if (state.get("demand") or {}).get("items") else "end"


async def retrieve_candidates_node(state: EvaluationState) -> dict[str, Any]:
    """节点2：结构化过滤（Java）+ 语义检索（pgvector）找候选供应商。"""
    started = time.perf_counter()
    async with SessionLocal() as db:
        result = await candidate_service.find_candidates(db, CandidateRequest(
            demand_text=state.get("demand_text") or "",
            category_codes=state.get("category_codes") or [],
            keyword=state.get("keyword"),
            candidate_limit=max(settings.evaluation_candidate_limit * 4, 20),
            chunk_top_k=settings.evaluation_chunk_top_k,
        ))
    candidates = (result.get("candidates") or [])[: settings.evaluation_candidate_limit]

    await tool_service.write_agent_log(
        state["run_id"], "retrieve_candidates", "SUCCESS",
        input_summary=f"品类 {','.join(state.get('category_codes') or []) or '不限'}，关键词 {state.get('keyword') or '无'}",
        output_summary=f"候选 {len(candidates)} 家：" + "、".join(c.get("name") or "" for c in candidates),
        duration_ms=_duration_ms(started),
    )
    return {"candidates": candidates}


async def verify_qualifications_node(state: EvaluationState) -> dict[str, Any]:
    """节点3：资质有效期与品类覆盖校验，不合格的剔掉并写明原因。"""
    started = time.perf_counter()
    qualified: list[dict[str, Any]] = []
    rejected: list[dict[str, Any]] = []
    for candidate in state.get("candidates") or []:
        qualification = candidate.get("qualification") or {}
        if qualification.get("ok"):
            qualified.append(candidate)
        else:
            reasons = []
            if qualification.get("missing"):
                reasons.append("缺少" + "、".join(qualification["missing"]))
            if qualification.get("expired"):
                reasons.append("资质过期：" + "、".join(qualification["expired"]))
            rejected.append({
                "supplierId": candidate.get("supplier_id"),
                "supplierName": candidate.get("name"),
                "reason": "；".join(reasons) or "资质校验未通过",
            })

    status = state.get("status") or "RUNNING"
    error = ""
    if not qualified:
        status = "NO_SUPPLIER"
        error = "没有资质合格的可询价供应商"

    qualified_names = "、".join(c.get("name") or "" for c in qualified)
    rejected_text = "；".join(
        f"{r.get('supplierName')}（{r.get('reason')}）" for r in rejected
    )
    output_summary = f"合格 {len(qualified)} 家" + (f"：{qualified_names}" if qualified_names else "")
    if rejected:
        output_summary += f"；剔除 {len(rejected)} 家：{rejected_text}"

    await tool_service.write_agent_log(
        state["run_id"], "verify_qualifications", "SUCCESS" if qualified else "SKIPPED",
        input_summary=f"候选 {len(state.get('candidates') or [])} 家",
        output_summary=output_summary,
        duration_ms=_duration_ms(started),
        error_msg=error or None,
    )
    return {"qualified": qualified, "rejected": rejected, "status": status, "error": error}


def route_after_verify(state: EvaluationState) -> str:
    return "continue" if state.get("qualified") else "end"


async def create_inquiry_node(state: EvaluationState) -> dict[str, Any]:
    """节点4：给合格候选创建询价单并触发发信，然后中断等报价。"""
    started = time.perf_counter()
    supplier_ids = [int(item["supplier_id"]) for item in state.get("qualified") or []]
    qualified_names = "、".join(str(item.get("name") or item.get("supplier_id")) for item in state.get("qualified") or [])
    inquiry = await tool_service.create_inquiry(
        state["demand_id"], supplier_ids, state.get("deadline_hours") or 72
    )
    inquiry_id = inquiry.get("inquiryId") or inquiry.get("inquiry_id")
    await tool_service.write_agent_log(
        state["run_id"], "create_inquiry", "SUCCESS",
        input_summary=f"合格供应商 {len(supplier_ids)} 家：{qualified_names}",
        output_summary=f"询价单 {inquiry.get('inquiryNo') or inquiry_id} 已创建并触发发信，截止 {inquiry.get('deadline')}",
        duration_ms=_duration_ms(started),
    )
    return {
        "inquiry_id": inquiry_id,
        "status": "WAITING_QUOTES",
        "error": "",
    }


async def compare_quotes_node(state: EvaluationState) -> dict[str, Any]:
    """节点5：收回报价后做六维比价，金额与排名全部由代码计算。"""
    started = time.perf_counter()
    inquiry_id = state.get("inquiry_id")
    quotes = state.get("quotes") or []
    if not quotes and inquiry_id:
        quotes = await tool_service.fetch_quotes(inquiry_id)
    if not quotes:
        raise RuntimeError("询价截止仍没有收到任何报价，无法比价")

    scoring = scoring_service.score_quotes(
        state.get("demand") or {}, state.get("qualified") or [], quotes
    )
    report_md = await build_report(state.get("demand") or {}, scoring)
    report_json = {
        "decision": scoring["decision"],
        "decisionText": scoring["decision_text"],
        "ranking": scoring["ranking"],
        "riskFlags": scoring["risk_flags"],
        "supplierScores": [
            {"supplierId": row["supplier_id"], "supplierName": row["supplier_name"],
             "totalScore": row["total_score"], "totalAmount": row["total_amount"], "rank": row["rank"]}
            for row in scoring["supplier_scores"]
        ],
        "generatedAt": scoring["generated_at"],
    }

    await tool_service.save_result(state["run_id"], {
        "scores": scoring["scores"],
        "ranking": scoring["ranking"],
        "riskFlags": scoring["risk_flags"],
        "recommendedSupplierId": scoring["recommended_supplier_id"],
        "reportMd": report_md,
        "reportJson": report_json,
    })
    await tool_service.write_agent_log(
        state["run_id"], "compare_quotes", "SUCCESS",
        input_summary=f"收到报价 {len(quotes)} 份",
        output_summary=f"排名第一 {scoring['recommended_supplier_name']} "
                       f"总分 {scoring['ranking'][0]['score'] if scoring['ranking'] else 0}，结论 {scoring['decision_text']}",
        duration_ms=_duration_ms(started),
    )
    return {
        "quotes": quotes,
        "scores": scoring["scores"],
        "supplier_scores": scoring["supplier_scores"],
        "ranking": scoring["ranking"],
        "risk_flags": scoring["risk_flags"],
        "recommended_supplier_id": scoring["recommended_supplier_id"],
        "recommended_supplier_name": scoring["recommended_supplier_name"],
        "decision": scoring["decision"],
        "decision_text": scoring["decision_text"],
        "report_md": report_md,
        "report_json": report_json,
        "status": "WAITING_HUMAN",
        "error": "",
    }


async def build_report(demand: dict[str, Any], scoring: dict[str, Any]) -> str:
    """大模型只写文字版报告；不可用时退回规则模板（数字完全一致）。"""
    fallback = scoring_service.build_report_markdown(demand, scoring)
    if not settings.llm_enabled or not settings.evaluation_report_with_llm:
        return fallback
    rows = "\n".join(
        f"- 第{row['rank']}名 {row['supplierName']}：总分 {row['score']:.2f}，报价 {row['totalAmount']:.2f} 元；{row['reason']}"
        for row in scoring["ranking"]
    )
    dimension_rows = "\n".join(
        f"- {row['supplier_name']}（总分 {row['total_score']:.2f}）：" + "；".join(
            f"{scoring_service.DIMENSION_NAMES[d['dimension']]} {d['score']:.1f}（{d['reason']}）"
            for d in row["dimensions"]
        )
        for row in scoring["supplier_scores"]
    )
    risk_rows = "\n".join(
        f"- {flag['supplierName']}：{flag['message']}" for flag in scoring["risk_flags"]
    ) or "无"
    user_prompt = (
        f"需求：{_pick(demand, 'title') or ''}\n"
        f"系统结论：{scoring['decision_text']}\n"
        f"推荐供应商：{scoring['recommended_supplier_name'] or '无'}\n"
        f"排名：\n{rows}\n分维度：\n{dimension_rows}\n风险：\n{risk_rows}\n"
        "请按“结论 → 排名表 → 分维度要点 → 风险提示 → 建议动作”写 Markdown 报告，不要新增数字。"
    )
    try:
        data = await llm_service.chat_json(REPORT_SYSTEM_PROMPT, user_prompt)
        text = (data or {}).get("report_md") or (data or {}).get("reportMd")
        return text.strip() if isinstance(text, str) and text.strip() else fallback
    except Exception as exc:
        logger.warning("大模型撰写比选报告失败，使用规则模板：%s", exc)
        return fallback


async def confirm_gate_node(state: EvaluationState) -> dict[str, Any]:
    """节点6：人工确认节点（图在此前中断等待）。确认继续，驳回回到找候选重跑。"""
    decision = (state.get("human_decision") or "").upper()
    comment = state.get("human_comment") or ""
    if decision == "REJECT":
        await tool_service.write_agent_log(
            state["run_id"], "manual_confirm", "SUCCESS",
            input_summary="人工驳回",
            output_summary=f"驳回原因：{comment or '未填写'}，重新开始找候选",
            duration_ms=0,
        )
        # 清空上一轮报价与结论，回到找候选节点重跑
        return {
            "gate_result": "REJECT",
            "human_decision": "",
            "selected_supplier_id": None,
            "inquiry_id": None,
            "quotes": [],
            "scores": [],
            "supplier_scores": [],
            "ranking": [],
            "risk_flags": [],
            "recommended_supplier_id": None,
            "recommended_supplier_name": "",
            "report_md": "",
            "report_json": {},
            "status": "RUNNING",
            "error": "",
        }
    selected_id = state.get("selected_supplier_id")
    chosen = None
    if selected_id is not None:
        for row in state.get("ranking") or []:
            if str(row.get("supplierId")) == str(selected_id):
                chosen = row
                break
    if chosen and str(selected_id) != str(state.get("recommended_supplier_id")):
        confirm_summary = (
            f"人工指定成交供应商 {chosen.get('supplierName')}（第 {chosen.get('rank')} 名，非 AI 推荐），"
            f"备注：{comment or '无'}"
        )
    elif chosen:
        confirm_summary = f"确认 AI 推荐供应商 {chosen.get('supplierName')}，备注：{comment or '无'}"
    else:
        confirm_summary = f"确认推荐供应商 {state.get('recommended_supplier_name')}，备注：{comment or '无'}"
    await tool_service.write_agent_log(
        state["run_id"], "manual_confirm", "SUCCESS",
        input_summary="人工确认",
        output_summary=confirm_summary,
        duration_ms=0,
    )
    return {"gate_result": "CONFIRM", "status": "WAITING_HUMAN", "error": ""}


def route_after_gate(state: EvaluationState) -> str:
    gate_result = state.get("gate_result")
    if gate_result == "CONFIRM":
        return "finalize"
    if gate_result == "REJECT":
        return "retry"
    return "end"


async def finalize_node(state: EvaluationState) -> dict[str, Any]:
    """节点7：生成最终结论，并让 Java 落一张采购订单草稿。
    若人工在决策时指定了供应商（selected_supplier_id），按指定的成交供应商下单。"""
    started = time.perf_counter()
    selected_id = state.get("selected_supplier_id")
    chosen = None
    if selected_id is not None:
        for row in state.get("ranking") or []:
            if str(row.get("supplierId")) == str(selected_id):
                chosen = row
                break
    chosen_name = (chosen or {}).get("supplierName") or state.get("recommended_supplier_name")
    is_manual_choice = bool(selected_id is not None and str(selected_id) != str(state.get("recommended_supplier_id")))
    draft = await tool_service.create_po_draft(state["run_id"], selected_id if chosen else None)
    await tool_service.write_agent_log(
        state["run_id"], "finalize", "SUCCESS",
        input_summary=(
            f"人工指定成交供应商 {chosen_name}（第 {chosen.get('rank')} 名，与推荐不同）"
            if is_manual_choice else f"采用推荐供应商 {state.get('recommended_supplier_name')}"
        ),
        output_summary=f"采购订单 {draft.get('poNo') or draft.get('poId')} 已生成，金额 {draft.get('totalAmount')}，结论 {state.get('decision_text')}",
        duration_ms=_duration_ms(started),
    )
    report_json = dict(state.get("report_json") or {})
    report_json["poDraftId"] = draft.get("poId")
    report_json["poDraftNo"] = draft.get("poNo")
    return {"status": "COMPLETED", "report_json": report_json, "error": ""}
