package org.td.receipt.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.order.domain.PurchaseOrder;
import org.td.receipt.domain.PoReceipt;
import org.td.receipt.domain.ReceiptItem;

import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "到货单详情")
public class ReceiptDetailVO {

    private PoReceipt receipt;

    private List<ReceiptItem> items = new ArrayList<>();

    private PurchaseOrder order;
}
