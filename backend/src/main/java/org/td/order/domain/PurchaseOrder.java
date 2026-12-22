package org.td.order.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "采购订单")
public class PurchaseOrder extends BaseDomain {

    private String poNo;

    private Long supplierId;

    private Long demandId;

    private Long evaluationRunId;

    @Schema(description = "SYSTEM/PHONE/MANUAL")
    private String source;

    @Schema(description = "DRAFT/PENDING_APPROVAL/APPROVED/SENT/ACCEPTED/SHIPPED/PARTIALLY_RECEIVED/RECEIVED/CLOSED/REJECTED/EXPIRED/NEED_MANUAL")
    private String status;

    private BigDecimal totalAmount;

    private String currency;

    private Long warehouseId;

    @Schema(description = "收货地址快照 JSON")
    private String shipTo;

    private String paymentTerms;

    private LocalDate expectedDeliveryDate;

    private LocalDateTime confirmDeadline;

    private LocalDateTime sentAt;

    private LocalDateTime acceptedAt;

    private LocalDateTime rejectedAt;

    private String rejectReason;

    private LocalDateTime expiredAt;

    private LocalDateTime closedAt;

    private String closeReason;

    private Long previousPoId;

    private Integer fallbackRank;

    private Integer remindCount;

    private Long createdBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;

    @Schema(description = "详情返回时填充")
    private List<PoItem> items;

    @Schema(description = "列表展示用：供应商名称")
    private String supplierName;
}
