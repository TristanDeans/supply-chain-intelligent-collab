package org.td.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "人工决策执行结果")
public class AgentDecisionVO {

    @Schema(description = "是否真正改变了流程（UNCLEAR 时为 false）")
    private Boolean executed;

    @Schema(description = "CONFIRM/SELECT/REJECT/UNCLEAR")
    private String intent;

    @Schema(description = "AI 给采购员的回复")
    private String reply;

    private String runStatus;

    private Long supplierId;

    private String supplierName;

    private Long poId;

    private String poNo;

    private String orderStatus;

    @Schema(description = "是否已自动发送订单邮件")
    private Boolean sent;

    @Schema(description = "是否走了二次确认（金额≥5万或新供应商首单）")
    private Boolean secondConfirmUsed;

    private String emailMessage;
}