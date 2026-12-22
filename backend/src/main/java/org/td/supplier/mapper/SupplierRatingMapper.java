package org.td.supplier.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.supplier.domain.SupplierRating;

import java.util.List;

public interface SupplierRatingMapper extends BaseMapper<SupplierRating> {

    SupplierRating loadLatestBySupplierId(@Param("supplierId") Long supplierId);

    List<SupplierRating> listBySupplierId(@Param("supplierId") Long supplierId);

    /**
     * 履约记录的条数，不足 3 条时不计算履约分（新供应商）。
     */
    Integer countTradeRecords(@Param("supplierId") Long supplierId);

    Integer countTradeByType(@Param("supplierId") Long supplierId, @Param("recordType") String recordType);
}
