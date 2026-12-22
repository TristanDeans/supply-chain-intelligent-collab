package org.td.demand.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.demand.domain.DemandItem;

import java.util.List;

public interface DemandItemMapper extends BaseMapper<DemandItem> {

    List<DemandItem> listByDemandId(@Param("demandId") Long demandId);

    void deleteByDemandId(@Param("demandId") Long demandId);
}
