package org.td.inventory.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.inventory.domain.Stock;

import java.util.List;

public interface StockMapper extends BaseMapper<Stock> {

    Stock loadByMaterialAndWarehouse(@Param("materialId") Long materialId, @Param("warehouseId") Long warehouseId);

    /**
     * 库存页列表：物料 + 仓库 + 三口径。
     */
    List<Stock> listStock(@Param("keyword") String keyword, @Param("warehouseId") Long warehouseId);
}
