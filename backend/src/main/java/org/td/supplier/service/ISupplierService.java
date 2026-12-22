package org.td.supplier.service;

import org.td.basic.util.PageData;
import org.td.supplier.domain.Supplier;
import org.td.supplier.dto.SupplierDetailVO;
import org.td.supplier.query.SupplierQuery;

import java.util.List;

public interface ISupplierService {

    PageData<Supplier> queryPage(SupplierQuery query);

    List<Supplier> loadAll();

    SupplierDetailVO detail(Long id);

    /**
     * 停用 / 拉黑 / 恢复启用。
     */
    void changeStatus(Long id, String status);
}
