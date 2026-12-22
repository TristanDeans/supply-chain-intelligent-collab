package org.td.inquiry.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "公开页时效凭据")
public class AccessToken extends BaseDomain {

    @Schema(description = "QUOTE/PO")
    private String scope;

    @Schema(description = "SHA-256(token)，不存明文")
    private String tokenHash;

    private Long inquiryId;

    private Long poId;

    private Long supplierId;

    private LocalDateTime expiresAt;

    private LocalDateTime revokedAt;

    private Integer visitCount;

    private LocalDateTime firstVisitAt;

    private LocalDateTime lastSubmitAt;

    private LocalDateTime createdAt;
}
