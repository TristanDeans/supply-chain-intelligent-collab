package org.td.supplier.service;

import org.springframework.web.multipart.MultipartFile;
import org.td.basic.util.PageData;
import org.td.supplier.domain.SupplierApplication;
import org.td.supplier.dto.SupplierApplyRequest;
import org.td.supplier.dto.SupplierDetailVO;
import org.td.supplier.query.SupplierApplicationQuery;

import java.util.List;

public interface ISupplierApplyService {

    /**
     * 供应商公开注册：写 supplier(PENDING_REVIEW) + 申请快照 + 产品目录 + 资质 + 文件。
     */
    SupplierApplication apply(SupplierApplyRequest request, List<MultipartFile> files);

    PageData<SupplierApplication> queryPage(SupplierApplicationQuery query);

    /**
     * 审核详情：申请 + 供应商 + 产品 + 资质 + 文件预签名地址。
     */
    SupplierDetailVO applicationDetail(Long applicationId);
}
