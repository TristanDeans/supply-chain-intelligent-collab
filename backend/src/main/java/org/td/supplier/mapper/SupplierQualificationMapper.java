package org.td.supplier.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.supplier.domain.SupplierQualification;

import java.time.LocalDateTime;
import java.util.List;

public interface SupplierQualificationMapper extends BaseMapper<SupplierQualification> {

    List<SupplierQualification> listBySupplierId(@Param("supplierId") Long supplierId);

    List<SupplierQualification> listBySupplierIds(@Param("ids") List<Long> ids);

    void removeBySupplierId(@Param("supplierId") Long supplierId);

    void updateVerifyStatusBySupplierId(@Param("supplierId") Long supplierId, @Param("verifyStatus") String verifyStatus,
                                        @Param("verifiedBy") Long verifiedBy, @Param("verifiedAt") LocalDateTime verifiedAt);
}
