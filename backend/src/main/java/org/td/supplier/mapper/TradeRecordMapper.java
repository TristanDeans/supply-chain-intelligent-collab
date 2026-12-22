package org.td.supplier.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.supplier.domain.TradeRecord;

public interface TradeRecordMapper extends BaseMapper<TradeRecord> {

    int markConsumed(@Param("supplierId") Long supplierId);
}
