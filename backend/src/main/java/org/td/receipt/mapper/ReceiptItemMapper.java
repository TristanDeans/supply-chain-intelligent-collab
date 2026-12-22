package org.td.receipt.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.receipt.domain.ReceiptItem;

import java.util.List;

public interface ReceiptItemMapper extends BaseMapper<ReceiptItem> {

    List<ReceiptItem> listByReceiptId(@Param("receiptId") Long receiptId);
}
