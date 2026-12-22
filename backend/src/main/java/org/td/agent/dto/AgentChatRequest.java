package org.td.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "AI 助手通用对话入参")
public class AgentChatRequest {

    @Schema(description = "用户本轮自然语言输入")
    private String message;

    @Schema(description = "最近若干轮纯文本对话历史（仅 user/assistant），用于多轮指代")
    private List<AgentChatTurn> history = new ArrayList<>();
}
