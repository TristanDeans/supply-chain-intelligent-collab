package org.td.inquiry.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "询价-供应商关联")
public class InquirySupplier extends BaseDomain {

    private Long inquiryId;

    private Long supplierId;

    @Schema(description = "PENDING/SENT/FAILED")
    private String sendStatus;

    private LocalDateTime sentAt;

    private Integer retryCount;

    private String lastError;

    @Schema(description = "首次回价时间")
    private LocalDateTime respondedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
