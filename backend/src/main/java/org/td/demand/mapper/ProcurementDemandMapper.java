package org.td.demand.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.demand.domain.ProcurementDemand;

public interface ProcurementDemandMapper extends BaseMapper<ProcurementDemand> {

    /**
     * 当天需求单号的最大序号，用于生成 REQ-yyyyMMdd-xxx。
     */
    Integer maxDailySeq(@Param("prefix") String prefix);

    void updateStatus(@Param("id") Long id, @Param("status") String status);
}
