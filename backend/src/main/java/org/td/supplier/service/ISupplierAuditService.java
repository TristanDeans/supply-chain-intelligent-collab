package org.td.supplier.service;

public interface ISupplierAuditService {

    /**
     * 审核通过：供应商启用、资质置为通过、触发评级重算。
     */
    void approve(Long applicationId, String comment);

    /**
     * 驳回申请，必须填原因。
     */
    void reject(Long applicationId, String comment);
}
