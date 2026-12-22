package org.td.receipt.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "登记到货入参")
public class ReceiptCreateRequest {

    private Long poId;

    private LocalDateTime arrivalAt;

    private String remark;

    private List<ReceiptItemRequest> items = new ArrayList<>();

    @Data
    @Schema(description = "到货明细行")
    public static class ReceiptItemRequest {

        private Long poItemId;

        private BigDecimal receivedQty;

        private BigDecimal qualifiedQty;

        private BigDecimal unqualifiedQty;

        private String unqualifiedReason;
    }
}
