package org.td.supplier.service.Impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.auth.context.LoginUserContext;
import org.td.auth.service.IAuditLogService;
import org.td.basic.util.TransactionHooks;
import org.td.inquiry.service.INotificationService;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierApplication;
import org.td.supplier.mapper.SupplierApplicationMapper;
import org.td.supplier.mapper.SupplierMapper;
import org.td.supplier.mapper.SupplierQualificationMapper;
import org.td.supplier.service.ISupplierAuditService;
import org.td.supplier.service.ISupplierRatingService;
import org.td.supplier.service.ISupplierVectorService;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class SupplierAuditServiceImpl implements ISupplierAuditService {

    private static final Logger log = LoggerFactory.getLogger(SupplierAuditServiceImpl.class);

    @Autowired
    private SupplierApplicationMapper applicationMapper;

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private SupplierQualificationMapper qualificationMapper;

    @Autowired
    private ISupplierRatingService ratingService;

    @Autowired
    private ISupplierVectorService vectorService;

    @Autowired
    private IAuditLogService auditLogService;

    @Autowired
    private INotificationService notificationService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long applicationId, String comment) {
        SupplierApplication application = loadPending(applicationId);
        Long operatorId = LoginUserContext.currentUserId();
        LocalDateTime now = LocalDateTime.now();

        Supplier supplier = supplierMapper.loadById(application.getSupplierId());
        if (supplier == null) {
            throw new RuntimeException("申请关联的供应商不存在");
        }
        supplier.setStatus("ACTIVE");
        supplier.setApprovedAt(now);
        supplier.setApprovedBy(operatorId);
        supplierMapper.update(supplier);

        applicationMapper.updateReview(applicationId, "APPROVED", operatorId, comment, now);
        qualificationMapper.updateVerifyStatusBySupplierId(supplier.getId(), "PASSED", operatorId, now);

        // 审核通过即触发资质评级（履约分等有交易记录后再算）
        ratingService.recalculate(supplier.getId());

        // 资料进知识库：失败不回滚审核，记一条审计便于人工补同步
        try {
            int chunks = vectorService.sync(supplier.getId());
            Map<String, Object> vectorTrace = new LinkedHashMap<>();
            vectorTrace.put("chunks", chunks);
            auditLogService.record("SUPPLIER_VECTOR_SYNC", "supplier", supplier.getId(), vectorTrace);
        } catch (Exception e) {
            log.warn("供应商向量化失败：{}", supplier.getId(), e);
            auditLogService.record("SUPPLIER_VECTOR_SYNC_FAILED", "supplier", supplier.getId(),
                    Map.of("error", String.valueOf(e.getMessage())));
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("supplierId", supplier.getId());
        detail.put("supplierCode", supplier.getCode());
        detail.put("comment", comment);
        auditLogService.record("SUPPLIER_APPROVE", "supplier_application", applicationId, detail);

        // 审核事务提交后再发通过通知；邮件服务异常不回滚审核结果。
        TransactionHooks.afterCommit(() -> {
            try {
                notificationService.sendSupplierApplyApproved(applicationId, comment);
            } catch (Exception e) {
                log.warn("供应商审核通过邮件发送异常：applicationId={}，{}", applicationId, e.getMessage());
            }
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long applicationId, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("驳回必须填写原因");
        }
        SupplierApplication application = loadPending(applicationId);
        Long operatorId = LoginUserContext.currentUserId();
        LocalDateTime now = LocalDateTime.now();

        supplierMapper.updateStatus(application.getSupplierId(), "REJECTED");
        applicationMapper.updateReview(applicationId, "REJECTED", operatorId, comment, now);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("supplierId", application.getSupplierId());
        detail.put("comment", comment);
        auditLogService.record("SUPPLIER_REJECT", "supplier_application", applicationId, detail);
    }

    private SupplierApplication loadPending(Long applicationId) {
        SupplierApplication application = applicationMapper.loadById(applicationId);
        if (application == null) {
            throw new RuntimeException("申请不存在");
        }
        if (!"PENDING".equals(application.getStatus())) {
            throw new RuntimeException("该申请已处理，不能重复审核");
        }
        return application;
    }
}
