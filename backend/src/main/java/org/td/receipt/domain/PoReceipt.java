package org.td.receipt.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "到货验收单")
public class PoReceipt extends BaseDomain {

    private String receiptNo;

    private Long poId;

    private LocalDateTime arrivalAt;

    private Long inspectorId;

    @Schema(description = "CREATED/INSPECTING/PASSED/PARTIAL_PASS/REJECTED/STOCKED")
    private String status;

    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Schema(description = "列表展示：订单号")
    private String poNo;

    @Schema(description = "列表展示：供应商名称")
    private String supplierName;
}
