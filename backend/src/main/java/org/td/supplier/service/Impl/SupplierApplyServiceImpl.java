package org.td.supplier.service.Impl;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.td.auth.service.IAuditLogService;
import org.td.basic.util.PageData;
import org.td.basic.util.TransactionHooks;
import org.td.inquiry.service.INotificationService;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierApplication;
import org.td.supplier.domain.SupplierDocument;
import org.td.supplier.domain.SupplierProduct;
import org.td.supplier.domain.SupplierQualification;
import org.td.supplier.dto.SupplierApplyRequest;
import org.td.supplier.dto.SupplierDetailVO;
import org.td.supplier.mapper.SupplierApplicationMapper;
import org.td.supplier.mapper.SupplierDocumentMapper;
import org.td.supplier.mapper.SupplierMapper;
import org.td.supplier.mapper.SupplierProductMapper;
import org.td.supplier.mapper.SupplierQualificationMapper;
import org.td.supplier.query.SupplierApplicationQuery;
import org.td.supplier.service.IFileStorageService;
import org.td.supplier.service.ISupplierApplyService;
import org.td.supplier.service.ISupplierService;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class SupplierApplyServiceImpl implements ISupplierApplyService {

    private static final Logger log = LoggerFactory.getLogger(SupplierApplyServiceImpl.class);

    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "pdf", "docx", "xlsx");
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final int MAX_FILE_COUNT = 10;
    private static final long MAX_TOTAL_SIZE = 40L * 1024 * 1024;

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private SupplierApplicationMapper applicationMapper;

    @Autowired
    private SupplierProductMapper productMapper;

    @Autowired
    private SupplierQualificationMapper qualificationMapper;

    @Autowired
    private SupplierDocumentMapper documentMapper;

    @Autowired
    private IFileStorageService fileStorageService;

    @Autowired
    private ISupplierService supplierService;

    @Autowired
    private IAuditLogService auditLogService;

    @Autowired
    private INotificationService notificationService;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SupplierApplication apply(SupplierApplyRequest request, List<MultipartFile> files) {
        validateRequest(request);
        List<MultipartFile> uploadFiles = files == null ? new ArrayList<>() : files;
        validateFiles(uploadFiles);

        Supplier existing = supplierMapper.loadByCreditCode(request.getUnifiedCreditCode());
        if (existing != null && !"REJECTED".equals(existing.getStatus())) {
            throw new RuntimeException("该统一社会信用代码已提交过申请或已是平台供应商");
        }
        Supplier emailOwner = supplierMapper.loadByContactEmail(request.getContactEmail());
        if (emailOwner != null
                && (existing == null || !emailOwner.getId().equals(existing.getId()))
                && !"REJECTED".equals(emailOwner.getStatus())) {
            throw new RuntimeException("该联系邮箱已被其他供应商使用");
        }

        Supplier supplier = existing == null ? new Supplier() : existing;
        boolean isNew = supplier.getId() == null;
        supplier.setName(request.getName().trim());
        supplier.setUnifiedCreditCode(request.getUnifiedCreditCode().trim());
        supplier.setLegalRep(request.getLegalRep());
        supplier.setScale(request.getScale());
        supplier.setProvince(request.getProvince());
        supplier.setCity(request.getCity());
        supplier.setAddress(request.getAddress());
        supplier.setContactName(request.getContactName());
        supplier.setContactPhone(request.getContactPhone());
        supplier.setContactEmail(request.getContactEmail().trim());
        supplier.setStatus("PENDING_REVIEW");
        if (isNew) {
            supplier.setId(IdUtil.getSnowflakeNextId());
            supplier.setCode(nextSupplierCode());
            supplier.setSource("APPLY");
            supplier.setRatingTag("NEW");
            supplierMapper.save(supplier);
        } else {
            // 驳回后重新提交：先清掉上一轮的产品目录与资质，避免重复计分
            productMapper.removeBySupplierId(supplier.getId());
            qualificationMapper.removeBySupplierId(supplier.getId());
            supplierMapper.update(supplier);
        }

        SupplierApplication application = new SupplierApplication();
        application.setId(IdUtil.getSnowflakeNextId());
        application.setSupplierId(supplier.getId());
        application.setApplicantName(blankToDefault(request.getApplicantName(), request.getContactName()));
        application.setPayload(toJson(request));
        application.setStatus("PENDING");
        applicationMapper.save(application);

        saveProducts(supplier.getId(), request.getProducts());
        saveQualificationsAndDocuments(supplier.getId(), request.getQualifications(), uploadFiles);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("supplierCode", supplier.getCode());
        detail.put("supplierName", supplier.getName());
        auditLogService.record("SUPPLIER_APPLY", "supplier_application", application.getId(), detail);

        // 成功提交并提交事务后再发送受理回执；邮件失败不影响申请本身。
        Long applicationId = application.getId();
        TransactionHooks.afterCommit(() -> {
            try {
                notificationService.sendSupplierApplyReceived(applicationId);
            } catch (Exception e) {
                log.warn("供应商入驻受理邮件发送异常：applicationId={}，{}", applicationId, e.getMessage());
            }
        });
        return application;
    }

    @Override
    public PageData<SupplierApplication> queryPage(SupplierApplicationQuery query) {
        Integer total = applicationMapper.queryCount(query);
        if (total == null || total == 0) {
            return new PageData<>();
        }
        return new PageData<>(total, applicationMapper.queryData(query));
    }

    @Override
    public SupplierDetailVO applicationDetail(Long applicationId) {
        SupplierApplication application = applicationMapper.loadById(applicationId);
        if (application == null) {
            throw new RuntimeException("申请不存在");
        }
        SupplierDetailVO vo = supplierService.detail(application.getSupplierId());
        vo.setApplication(application);
        return vo;
    }

    private void validateRequest(SupplierApplyRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("申请内容不能为空");
        }
        if (isBlank(request.getName())) {
            throw new IllegalArgumentException("企业名称必填");
        }
        if (isBlank(request.getUnifiedCreditCode())) {
            throw new IllegalArgumentException("统一社会信用代码必填");
        }
        if (isBlank(request.getContactEmail()) || !request.getContactEmail().contains("@")) {
            throw new IllegalArgumentException("联系人邮箱必填且格式正确");
        }
        if (request.getProducts() != null) {
            for (SupplierApplyRequest.ProductItem item : request.getProducts()) {
                if (item.getCategoryId() == null) {
                    throw new IllegalArgumentException("可供品类必须选择品类");
                }
                if (isBlank(item.getMaterialName())) {
                    throw new IllegalArgumentException("可供品类的物料名称必填");
                }
                if (item.getMoq() != null && item.getMoq().signum() <= 0) {
                    throw new IllegalArgumentException("物料 " + item.getMaterialName() + " 的 MOQ 必须大于 0");
                }
                if (item.getRefPrice() != null && item.getRefPrice().signum() < 0) {
                    throw new IllegalArgumentException("物料 " + item.getMaterialName() + " 的参考价不能为负数");
                }
                if (item.getLeadTimeDays() != null && item.getLeadTimeDays() <= 0) {
                    throw new IllegalArgumentException("物料 " + item.getMaterialName() + " 的交期必须为正整数天数");
                }
            }
        }
    }

    private void validateFiles(List<MultipartFile> files) {
        int count = 0;
        long totalSize = 0L;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            count++;
            if (count > MAX_FILE_COUNT) {
                throw new IllegalArgumentException("附件数量不能超过 " + MAX_FILE_COUNT + " 个");
            }
            if (file.getSize() > MAX_FILE_SIZE) {
                throw new IllegalArgumentException("文件 " + file.getOriginalFilename() + " 超过单文件 10MB 限制");
            }
            totalSize += file.getSize();
            if (totalSize > MAX_TOTAL_SIZE) {
                throw new IllegalArgumentException("全部附件合计不能超过 40MB，请压缩或删减部分文件");
            }
            String ext = extension(file.getOriginalFilename());
            if (!ALLOWED_EXT.contains(ext)) {
                throw new IllegalArgumentException("文件 " + file.getOriginalFilename() + " 类型不支持，仅限 jpg/jpeg/png/pdf/docx/xlsx");
            }
        }
    }

    private void saveProducts(Long supplierId, List<SupplierApplyRequest.ProductItem> items) {
        if (items == null) {
            return;
        }
        for (SupplierApplyRequest.ProductItem item : items) {
            SupplierProduct product = new SupplierProduct();
            product.setId(IdUtil.getSnowflakeNextId());
            product.setSupplierId(supplierId);
            product.setCategoryId(item.getCategoryId());
            product.setMaterialName(item.getMaterialName());
            product.setSpec(item.getSpec());
            product.setCraft(item.getCraft());
            product.setCapacity(item.getCapacity());
            product.setMoq(item.getMoq());
            product.setUnit(blankToDefault(item.getUnit(), "个"));
            product.setRefPrice(item.getRefPrice());
            product.setLeadTimeDays(item.getLeadTimeDays());
            product.setStatus("ACTIVE");
            productMapper.save(product);
        }
    }

    private void saveQualificationsAndDocuments(Long supplierId, List<SupplierApplyRequest.QualificationItem> items,
                                                List<MultipartFile> files) {
        List<SupplierQualification> saved = new ArrayList<>();
        if (items != null) {
            for (SupplierApplyRequest.QualificationItem item : items) {
                SupplierQualification qualification = new SupplierQualification();
                qualification.setId(IdUtil.getSnowflakeNextId());
                qualification.setSupplierId(supplierId);
                qualification.setQualType(blankToDefault(item.getQualType(), "OTHER"));
                qualification.setCertNo(item.getCertNo());
                qualification.setIssuer(item.getIssuer());
                qualification.setValidFrom(item.getValidFrom());
                qualification.setValidUntil(item.getValidUntil());
                qualification.setVerifyStatus("PENDING");
                qualificationMapper.save(qualification);
                saved.add(qualification);
            }
        }

        Set<Integer> usedIndexes = new HashSet<>();
        for (int i = 0; i < saved.size(); i++) {
            Integer fileIndex = items.get(i).getFileIndex();
            if (fileIndex == null || fileIndex < 0 || fileIndex >= files.size()) {
                continue;
            }
            MultipartFile file = files.get(fileIndex);
            if (file != null && !file.isEmpty()) {
                usedIndexes.add(fileIndex);
                saveDocument(supplierId, saved.get(i).getId(), saved.get(i).getQualType(), file);
            }
        }
        for (int i = 0; i < files.size(); i++) {
            if (usedIndexes.contains(i)) {
                continue;
            }
            MultipartFile file = files.get(i);
            if (file != null && !file.isEmpty()) {
                saveDocument(supplierId, null, "OTHER", file);
            }
        }
    }

    private void saveDocument(Long supplierId, Long qualificationId, String docType, MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            String objectKey = fileStorageService.upload(inputStream, file.getSize(),
                    file.getContentType(), file.getOriginalFilename());
            SupplierDocument document = new SupplierDocument();
            document.setId(IdUtil.getSnowflakeNextId());
            document.setSupplierId(supplierId);
            document.setQualificationId(qualificationId);
            document.setDocType(docType);
            document.setObjectKey(objectKey);
            document.setOriginalFilename(file.getOriginalFilename());
            document.setMimeType(file.getContentType());
            document.setFileSize(file.getSize());
            document.setVectorSync(0);
            documentMapper.save(document);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("读取上传文件失败：" + e.getMessage());
        }
    }

    private String nextSupplierCode() {
        Integer max = supplierMapper.maxCodeSeq();
        int seq = (max == null ? 0 : max) + 1;
        return String.format("SUP-%04d", seq);
    }

    private String extension(String filename) {
        if (filename == null) {
            return "";
        }
        int index = filename.lastIndexOf('.');
        if (index < 0 || index == filename.length() - 1) {
            return "";
        }
        return filename.substring(index + 1).toLowerCase();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String blankToDefault(String value, String defaultValue) {
        return isBlank(value) ? defaultValue : value;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new RuntimeException("申请内容序列化失败：" + e.getMessage());
        }
    }
}
