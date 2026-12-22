package org.td.supplier.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.supplier.domain.SupplierProduct;
import org.td.supplier.dto.SupplierProductVO;

import java.util.List;

public interface SupplierProductMapper extends BaseMapper<SupplierProduct> {

    List<SupplierProduct> listBySupplierId(@Param("supplierId") Long supplierId);

    List<SupplierProductVO> listWithCategoryBySupplierIds(@Param("ids") List<Long> ids);

    void removeBySupplierId(@Param("supplierId") Long supplierId);
}
