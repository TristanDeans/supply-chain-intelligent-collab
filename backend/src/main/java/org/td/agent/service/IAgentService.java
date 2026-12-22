package org.td.agent.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.td.agent.dto.AgentChatRequest;
import org.td.agent.dto.AgentDecisionRequest;
import org.td.agent.dto.AgentDecisionVO;
import org.td.agent.dto.AgentFlowVO;
import org.td.agent.dto.AgentStartRequest;
import org.td.agent.dto.AgentStartVO;

public interface IAgentService {

    /**
     * 新建需求后一键启动完整 AI 采购流程：DRAFT 时先 AI 解析，再启动评估图（找到候选并发出询价邮件）。
     */
    AgentStartVO startForDemand(Long demandId, AgentStartRequest request);

    /**
     * Agent 流程完整视图：需求、运行状态、节点日志、询价与报价、评估报告、对话消息、订单与邮件。
     */
    AgentFlowVO detail(Long runId);

    /**
     * 采购员告诉 AI 自己的决策：由 AI 解析为 CONFIRM/SELECT/REJECT 并驱动流程继续；
     * 确认下单时自动生成采购订单并发送订单邮件（若触发二次确认规则，本次决策同时视为二次确认）。
     */
    AgentDecisionVO decide(Long runId, AgentDecisionRequest request);

    /**
     * 等待报价阶段：用已收到的报价立即结束询价并比价（至少要有 1 家报价）。
     */
    void finishInquiry(Long runId);

    /**
     * AI 助手通用对话：AI 服务通过 MCP 调 Java 只读业务工具回答系统问题；
     * 若识别为新的采购意图，返回 action=CREATE_PROCUREMENT，由前端沿用原采购流程创建需求。
     */
    JsonNode chat(AgentChatRequest request);

    /**
     * AI 助手流式问答：把 Python SSE 字节流原样写给当前 HTTP 响应的输出流。
     * operatorId 在请求线程取出后显式传入，供 MCP 工具做数据权限校验。
     */
    void chatStream(AgentChatRequest request, Long operatorId, java.io.OutputStream outputStream);
}