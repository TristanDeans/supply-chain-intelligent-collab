package org.td.supplier.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "供应资质")
public class SupplierQualification extends BaseDomain {

    private Long supplierId;

    @Schema(description = "BUSINESS_LICENSE/ISO9001/...")
    private String qualType;

    private String certNo;

    private String issuer;

    private LocalDate validFrom;

    private LocalDate validUntil;

    @Schema(description = "OCR 抽取结果 JSON")
    private String ocrResult;

    @Schema(description = "PENDING/PASSED/FAILED/MANUAL")
    private String verifyStatus;

    private Long verifiedBy;

    private LocalDateTime verifiedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
