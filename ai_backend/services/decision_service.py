"""人工决策解析：把采购员对 AI 比选建议的回复（按钮文案或自然语言）解析成结构化意图。

输出统一为四类意图：
- CONFIRM：同意推荐方案，按推荐供应商下单
- SELECT ：指定排名中的某一家供应商下单
- REJECT ：驳回本轮比选，重新找供应商并询价
- UNCLEAR：看不懂，请用户再说清楚（不改状态）
"""

import logging
import re
from typing import Any

from config.settings import settings
from services import llm_service

logger = logging.getLogger(__name__)

DECISION_SYSTEM_PROMPT = """你是采购决策解析助手。采购员已经看完 AI 的比选报告与推荐建议，现在给出决定。
请判断采购员的意图，只输出 JSON：
{"intent":"CONFIRM 或 SELECT 或 REJECT","supplierId":供应商的数字ID或null,"reason":"用户的简短理由","reply":"给采购员的一句中文回复"}
规则：
1. 同意推荐/确认下单/可以/按推荐来 → CONFIRM，supplierId 为 null。
2. 明确选了另一家供应商（点名或说第几名）→ SELECT，supplierId 必须来自给定排名列表里的 supplierId。
3. 驳回/不同意/重新询价/换一批/不买了 → REJECT，supplierId 为 null。
4. reply 用简洁的中文，不要编造金额或排名之外的供应商。
5. 犹豫、暂缓、客套话（如“再考虑一下”“晚点回复”“再看看”“不着急”）不是任何决定，必须输出 UNCLEAR，绝不能输出 CONFIRM 或 REJECT。"""

_NUM_MAP = {"一": 1, "二": 2, "三": 3, "四": 4, "五": 5, "六": 6}
_REJECT_WORDS = [
    "驳回", "不同意", "不通过", "不可以", "不确认", "不买", "不要", "拒绝", "不行",
    "不考虑", "不采用", "重新询价", "重询", "重新找", "换一批", "重新比价", "换一家",
]
_CONFIRM_WORDS = ["同意", "确认", "可以", "下单", "按推荐", "就这样", "没问题", "采纳", "通过", "好的", "ok"]
# 犹豫 / 暂缓类表述：没有明确结论时必须先追问，绝不能当成同意或驳回（驳回会直接重新询价）
_AMBIGUOUS_WORDS = [
    "考虑", "想想", "再看看", "再看", "等一下", "等等", "稍后", "晚点", "回头",
    "再说", "不着急", "暂不", "暂时不", "不确定", "商量", "犹豫", "先不决定", "晚一点",
]


def _has_any(text: str, words: list[str]) -> bool:
    return any(word in text for word in words)


def _is_ambiguous_hold(text: str, hint: str | None) -> bool:
    """购买员只说“再考虑/晚点/商量一下”等犹豫话，且没有点按钮意图：一律不执行。"""
    if hint in ("CONFIRM", "REJECT", "SELECT"):
        return False
    compact = re.sub(r"\s+", "", text or "")
    if not _has_any(compact, _AMBIGUOUS_WORDS):
        return False
    # 明确驳回的按驳回处理；明确点名某家的按选供应商处理；其余犹豫表述一律先追问
    if _has_any(compact, _REJECT_WORDS):
        return False
    return True


def _find_supplier_by_text(text: str, ranking: list[dict[str, Any]]) -> dict[str, Any] | None:
    compact = re.sub(r"\s+", "", text)
    for row in ranking:
        name = re.sub(r"\s+", "", str(row.get("supplierName") or ""))
        if name and name in compact:
            return row
    # 也允许只写供应商名字里的核心字号（如“恒鑫”“精工”）
    for row in ranking:
        name = str(row.get("supplierName") or "")
        core = re.sub(r"(有限公司|有限责任公司|公司|股份|集团)$", "", name)
        core = re.sub(r"^[\u4e00-\u9fa5]{2}(省|市)", "", core)
        if len(core) >= 2 and core in text:
            return row
    m = re.search(r"第\s*(\d+)\s*名", text) or re.search(r"第([一二三四五六])", text)
    if m:
        raw = m.group(1)
        rank = int(raw) if raw.isdigit() else _NUM_MAP.get(raw)
        for row in ranking:
            if rank is not None and int(row.get("rank") or 0) == rank:
                return row
    return None


def _reply_for(intent: str, supplier: dict[str, Any] | None, ranking: list[dict[str, Any]],
               reason: str | None) -> str:
    if intent == "CONFIRM":
        name = str(ranking[0].get("supplierName")) if ranking else "推荐供应商"
        return f"好的，按你的决定采用推荐方案【{name}】。AI 现在生成采购订单并向供应商发送订单邮件。"
    if intent == "SELECT" and supplier:
        return (f"好的，按你的决定选择【{supplier.get('supplierName')}】（第 {supplier.get('rank')} 名）。"
                "AI 现在生成采购订单并向供应商发送订单邮件。")
    if intent == "REJECT":
        extra = f"原因：{reason}。" if reason else ""
        return f"收到，按你的意见驳回本轮比选。{extra}AI 将重新检索供应商并发起新一轮询价。"
    return "我没太理解你的决定。可以直接回复“同意推荐并下单”“选择某家供应商下单”，或“驳回，重新询价”。"


async def _load_snapshot(thread_id: str) -> dict[str, Any]:
    from graphs import evaluation_graph

    return await evaluation_graph.get_state(thread_id)


def _normalize(intent: str, supplier_id: Any, text: str,
               ranking: list[dict[str, Any]]) -> tuple[str, dict[str, Any] | None]:
    intent = (intent or "").upper().strip()
    if intent not in ("CONFIRM", "SELECT", "REJECT"):
        intent = "UNCLEAR"
    if intent == "SELECT":
        hit = None
        for row in ranking:
            if supplier_id is not None and str(row.get("supplierId")) == str(supplier_id):
                hit = row
                break
        if hit is None:
            hit = _find_supplier_by_text(text, ranking)
        if hit is None:
            # 用户说要选但没指明是谁：给出澄清提示
            return "UNCLEAR", None
        return "SELECT", hit
    return intent, None


def _fallback(text: str, ranking: list[dict[str, Any]]) -> tuple[str, dict[str, Any] | None]:
    if any(word in text for word in _REJECT_WORDS):
        return "REJECT", None
    supplier = _find_supplier_by_text(text, ranking)
    if supplier:
        return "SELECT", supplier
    if any(word in text for word in _CONFIRM_WORDS):
        return "CONFIRM", None
    return "UNCLEAR", None


async def parse_decision(thread_id: str, text: str, hint: str | None = None) -> dict[str, Any]:
    text = (text or "").strip()
    if not text:
        raise ValueError("请告诉 AI 你的决策")
    snapshot = await _load_snapshot(thread_id)
    ranking: list[dict[str, Any]] = snapshot.get("ranking") or []
    if snapshot.get("status") != "WAITING_HUMAN" and not ranking:
        raise ValueError("当前评估不在等待人工决策阶段")
    if hint:
        hint = hint.upper().strip()

    # 犹豫 / 暂缓类回复（如“我再考虑一下，晚点回复”）：不调大模型，不改变任何流程状态
    compact_text = re.sub(r"\s+", "", text)
    if _is_ambiguous_hold(text, hint) and _find_supplier_by_text(text, ranking) is None:
        return {
            "intent": "UNCLEAR",
            "supplierId": None,
            "supplierName": None,
            "reason": text[:200],
            "reply": "好的，你可以先对比一下。决定好了直接回复“同意推荐并下单”“选择某家供应商下单”或“驳回重新询价”。",
            "source": "rule",
        }

    intent: str | None = None
    supplier: dict[str, Any] | None = None
    reason: str | None = None
    source = "rule"

    # 快捷按钮直接带 hint，跳过语义猜测
    if hint in ("CONFIRM", "REJECT"):
        intent = hint
    elif hint == "SELECT":
        supplier = _find_supplier_by_text(text, ranking)
        if supplier is None and snapshot.get("recommendedSupplierId") is not None:
            # 没有点名就按推荐
            supplier = next((r for r in ranking if str(r.get("supplierId")) == str(snapshot.get("recommendedSupplierId"))), None)
            intent = "CONFIRM" if supplier else "UNCLEAR"
        else:
            intent = "SELECT" if supplier else "UNCLEAR"
    else:
        # 先走规则；规则能明确判定就不调大模型，省钱且稳定
        intent, supplier = _fallback(text, ranking)
        if intent == "UNCLEAR" and settings.llm_enabled:
            try:
                rows = "\n".join(
                    f"- supplierId={row.get('supplierId')} 名称={row.get('supplierName')} 第{row.get('rank')}名 "
                    f"总分={row.get('score')} 报价={row.get('totalAmount')} 依据={row.get('reason')}"
                    for row in ranking
                )
                prompt = (f"AI 推荐结论：{snapshot.get('decisionText') or ''}\n"
                          f"推荐供应商：{snapshot.get('recommendedSupplierName') or '无'}\n"
                          f"参评排名：\n{rows}\n\n采购员的回复：{text}")
                data = await llm_service.chat_json(DECISION_SYSTEM_PROMPT, prompt)
                intent, supplier = _normalize(
                    str((data or {}).get("intent") or ""),
                    (data or {}).get("supplierId"),
                    text,
                    ranking,
                )
                reason = str((data or {}).get("reason") or "").strip() or None
                reply = str((data or {}).get("reply") or "").strip()
                # 大模型兜底守卫：没有 hint 时，“同意/驳回”必须能在原文里找到明确措辞；
                # 否则（例如“我再考虑一下”）一律判为 UNCLEAR，绝不误触发重新询价或自动下单
                if not hint:
                    compact = re.sub(r"\s+", "", text)
                    if intent == "REJECT" and not _has_any(compact, _REJECT_WORDS):
                        intent, supplier = "UNCLEAR", None
                    elif intent == "CONFIRM" and not _has_any(compact, _CONFIRM_WORDS):
                        intent, supplier = "UNCLEAR", None
                if intent == "UNCLEAR":
                    reply = ""
                source = "llm"
                if intent != "UNCLEAR" and reply:
                    return {
                        "intent": intent,
                        "supplierId": int(supplier["supplierId"]) if supplier else None,
                        "supplierName": supplier.get("supplierName") if supplier else None,
                        "reason": reason or text[:200],
                        "reply": reply,
                        "source": source,
                    }
            except Exception as exc:
                logger.warning("大模型解析决策失败，退回规则：%s", exc)

    if intent is None:
        intent, supplier = _fallback(text, ranking)
    reply = _reply_for(intent, supplier, ranking, reason or text[:200] if intent == "REJECT" else None)
    return {
        "intent": intent,
        "supplierId": int(supplier["supplierId"]) if supplier else None,
        "supplierName": supplier.get("supplierName") if supplier else None,
        "reason": reason or text[:200],
        "reply": reply,
        "source": source,
    }