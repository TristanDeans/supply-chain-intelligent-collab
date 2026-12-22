package org.td.order.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.order.domain.PoItem;

import java.util.List;

public interface PoItemMapper extends BaseMapper<PoItem> {

    List<PoItem> listByPoId(@Param("poId") Long poId);
}
