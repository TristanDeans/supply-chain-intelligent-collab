package org.td.order.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.order.domain.PurchaseOrder;

import java.util.List;

public interface PurchaseOrderMapper extends BaseMapper<PurchaseOrder> {

    PurchaseOrder loadByEvaluationRunId(@Param("evaluationRunId") Long evaluationRunId);

    List<PurchaseOrder> listByDemandId(@Param("demandId") Long demandId);

    List<PurchaseOrder> listByStatus(@Param("status") String status);

    List<PurchaseOrder> listByEvaluationRunId(@Param("evaluationRunId") Long evaluationRunId);

    int countBySupplier(@Param("supplierId") Long supplierId);

    Integer maxDailySeq(@Param("prefix") String prefix);
}
