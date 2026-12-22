package org.td.inventory.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.inventory.domain.StockMovement;

import java.math.BigDecimal;
import java.util.List;

public interface StockMovementMapper extends BaseMapper<StockMovement> {

    List<StockMovement> listMovements(@Param("materialId") Long materialId,
                                      @Param("warehouseId") Long warehouseId,
                                      @Param("limit") int limit);

    BigDecimal sumByBucket(@Param("materialId") Long materialId,
                           @Param("warehouseId") Long warehouseId,
                           @Param("stockBucket") String stockBucket);
}
