package org.td.receipt.service;

import org.td.basic.util.PageData;
import org.td.receipt.domain.PoReceipt;
import org.td.receipt.dto.ReceiptCreateRequest;
import org.td.receipt.dto.ReceiptDetailVO;
import org.td.receipt.query.ReceiptQuery;

public interface IReceiptService {

    PageData<PoReceipt> queryPage(ReceiptQuery query);

    ReceiptDetailVO detail(Long id);

    /**
     * 登记到货：单据进入待检，待检库存增加。
     */
    Long create(ReceiptCreateRequest request);

    /**
     * 确认入库：合格记在库、实收扣在途/待检、订单行累计、写交易记录并重算评级。
     */
    void confirm(Long id);
}
