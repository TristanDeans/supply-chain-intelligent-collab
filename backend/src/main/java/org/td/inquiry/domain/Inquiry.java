package org.td.inquiry.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "询价单")
public class Inquiry extends BaseDomain {

    private String inquiryNo;

    private Long demandId;

    @Schema(description = "CREATED/SENT/PARTIAL/READY/EVALUATED/APPROVED/TIMEOUT/CANCELLED")
    private String status;

    private LocalDateTime deadline;

    private LocalDateTime sentAt;

    private LocalDateTime closedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
