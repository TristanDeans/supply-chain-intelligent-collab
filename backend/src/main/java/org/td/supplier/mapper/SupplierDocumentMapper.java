package org.td.supplier.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.supplier.domain.SupplierDocument;

import java.util.List;

public interface SupplierDocumentMapper extends BaseMapper<SupplierDocument> {

    List<SupplierDocument> listBySupplierId(@Param("supplierId") Long supplierId);

    List<SupplierDocument> listBySupplierIdAndType(@Param("supplierId") Long supplierId, @Param("docType") String docType);

    void updateVectorSync(@Param("id") Long id, @Param("vectorSync") Integer vectorSync);
}
