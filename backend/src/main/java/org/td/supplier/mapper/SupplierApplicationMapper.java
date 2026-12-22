package org.td.supplier.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.supplier.domain.SupplierApplication;

import java.time.LocalDateTime;
import java.util.List;

public interface SupplierApplicationMapper extends BaseMapper<SupplierApplication> {

    List<SupplierApplication> listBySupplierId(@Param("supplierId") Long supplierId);

    void updateReview(@Param("id") Long id, @Param("status") String status,
                      @Param("reviewerId") Long reviewerId, @Param("comment") String comment,
                      @Param("reviewedAt") LocalDateTime reviewedAt);
}
