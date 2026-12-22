package org.td.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "AI 助手对话历史中的一条纯文本消息")
public class AgentChatTurn {

    @Schema(description = "user 或 assistant")
    private String role;

    @Schema(description = "消息文本")
    private String content;
}
