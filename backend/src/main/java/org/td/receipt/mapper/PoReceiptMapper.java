package org.td.receipt.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.receipt.domain.PoReceipt;

public interface PoReceiptMapper extends BaseMapper<PoReceipt> {

    Integer maxDailySeq(@Param("prefix") String prefix);
}
