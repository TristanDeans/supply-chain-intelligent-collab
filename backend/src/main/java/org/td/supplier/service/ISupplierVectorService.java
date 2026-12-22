package org.td.supplier.service;

/**
 * 供应商知识库同步：把主档、产品目录、资质推给 AI 服务切块向量化。
 */
public interface ISupplierVectorService {

    /**
     * 整家覆盖同步，返回写入的检索块数量。
     */
    int sync(Long supplierId);

    /**
     * 删除该供应商全部检索块。
     */
    void delete(Long supplierId);
}
