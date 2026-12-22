package org.td.supplier.service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.td.auth.service.IAuditLogService;
import org.td.basic.util.PageData;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierDocument;
import org.td.supplier.domain.SupplierRating;
import org.td.supplier.dto.SupplierDetailVO;
import org.td.supplier.mapper.SupplierDocumentMapper;
import org.td.supplier.mapper.SupplierMapper;
import org.td.supplier.mapper.SupplierProductMapper;
import org.td.supplier.mapper.SupplierQualificationMapper;
import org.td.supplier.mapper.SupplierRatingMapper;
import org.td.supplier.query.SupplierQuery;
import org.td.supplier.service.IFileStorageService;
import org.td.supplier.service.ISupplierService;
import org.td.supplier.service.ISupplierVectorService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class SupplierServiceImpl implements ISupplierService {

    private static final Logger log = LoggerFactory.getLogger(SupplierServiceImpl.class);

    private static final Set<String> ALLOWED_STATUS = Set.of(
            "PENDING_REVIEW", "ACTIVE", "REJECTED", "INACTIVE", "BLACKLIST");

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private SupplierProductMapper productMapper;

    @Autowired
    private SupplierQualificationMapper qualificationMapper;

    @Autowired
    private SupplierDocumentMapper documentMapper;

    @Autowired
    private SupplierRatingMapper ratingMapper;

    @Autowired
    private IFileStorageService fileStorageService;

    @Autowired
    private ISupplierVectorService vectorService;

    @Autowired
    private IAuditLogService auditLogService;

    @Override
    public PageData<Supplier> queryPage(SupplierQuery query) {
        Integer total = supplierMapper.queryCount(query);
        if (total == null || total == 0) {
            return new PageData<>();
        }
        return new PageData<>(total, supplierMapper.queryData(query));
    }

    @Override
    public List<Supplier> loadAll() {
        return supplierMapper.loadAll();
    }

    @Override
    public SupplierDetailVO detail(Long id) {
        Supplier supplier = supplierMapper.loadById(id);
        if (supplier == null) {
            throw new RuntimeException("供应商不存在");
        }
        SupplierDetailVO vo = new SupplierDetailVO();
        vo.setSupplier(supplier);
        vo.setProducts(productMapper.listBySupplierId(id));
        vo.setQualifications(qualificationMapper.listBySupplierId(id));
        vo.setDocuments(toDocumentVOs(documentMapper.listBySupplierId(id)));
        SupplierRating latest = ratingMapper.loadLatestBySupplierId(id);
        vo.setLatestRating(latest);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, String status) {
        if (status == null || !ALLOWED_STATUS.contains(status)) {
            throw new IllegalArgumentException("不支持的状态：" + status);
        }
        Supplier supplier = supplierMapper.loadById(id);
        if (supplier == null) {
            throw new RuntimeException("供应商不存在");
        }
        supplierMapper.updateStatus(id, status);
        // 非启用状态不能作为候选：从知识库摘掉；恢复启用时重新同步
        try {
            if ("ACTIVE".equals(status)) {
                vectorService.sync(id);
            } else {
                vectorService.delete(id);
            }
        } catch (Exception e) {
            log.warn("供应商状态变更后同步知识库失败：{}", id, e);
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("from", supplier.getStatus());
        detail.put("to", status);
        auditLogService.record("SUPPLIER_STATUS", "supplier", id, detail);
    }

    private List<SupplierDetailVO.DocumentVO> toDocumentVOs(List<SupplierDocument> documents) {
        List<SupplierDetailVO.DocumentVO> list = new ArrayList<>();
        for (SupplierDocument document : documents) {
            SupplierDetailVO.DocumentVO vo = new SupplierDetailVO.DocumentVO();
            vo.setId(document.getId());
            vo.setQualificationId(document.getQualificationId());
            vo.setDocType(document.getDocType());
            vo.setOriginalFilename(document.getOriginalFilename());
            vo.setMimeType(document.getMimeType());
            vo.setFileSize(document.getFileSize());
            vo.setUrl(fileStorageService.presignedUrl(document.getObjectKey()));
            vo.setCreatedAt(document.getCreatedAt());
            list.add(vo);
        }
        return list;
    }
}
