package org.td.inquiry.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "通知发送记录")
public class NotificationLog extends BaseDomain {

    @Schema(description = "INQUIRY_SEND/PO_SEND/PO_REMIND/PO_CLOSE")
    private String bizType;

    private Long bizId;

    private String channel;

    private String recipient;

    private String template;

    private String subject;

    @Schema(description = "PENDING/SENT/FAILED")
    private String status;

    private Integer retryCount;

    private String errorMsg;

    private LocalDateTime sentAt;

    private LocalDateTime createdAt;
}
