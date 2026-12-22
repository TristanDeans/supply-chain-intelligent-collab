package org.td.supplier.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "供应商主档")
public class Supplier extends BaseDomain {

    @Schema(description = "供应商编码 SUP-0001")
    private String code;

    private String name;

    @Schema(description = "统一社会信用代码")
    private String unifiedCreditCode;

    @Schema(description = "法人")
    private String legalRep;

    @Schema(description = "规模 SMALL/MEDIUM/LARGE")
    private String scale;

    private String province;

    private String city;

    private String address;

    private String contactName;

    private String contactPhone;

    @Schema(description = "接收询价/PO 的邮箱")
    private String contactEmail;

    @Schema(description = "PENDING_REVIEW/ACTIVE/REJECTED/INACTIVE/BLACKLIST")
    private String status;

    @Schema(description = "来源 APPLY/IMPORT/MANUAL")
    private String source;

    @Schema(description = "综合分快照")
    private BigDecimal ratingTotal;

    @Schema(description = "NEW/NORMAL")
    private String ratingTag;

    private LocalDateTime approvedAt;

    private Long approvedBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
