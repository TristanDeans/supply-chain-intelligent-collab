package org.td.supplier.service.Impl;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierProduct;
import org.td.supplier.domain.SupplierQualification;
import org.td.supplier.domain.SupplierRating;
import org.td.supplier.mapper.SupplierMapper;
import org.td.supplier.mapper.SupplierProductMapper;
import org.td.supplier.mapper.SupplierQualificationMapper;
import org.td.supplier.mapper.SupplierRatingMapper;
import org.td.supplier.service.ISupplierRatingService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 供应商评级：资质分（文件齐全 40 + 有效期 20 + 一致性 20 + 目录完整度 20）
 * + 履约分（交易记录 ≥3 条才算）。交易不足时打 NEW 标签，综合分等于资质分。
 */
@Service
public class SupplierRatingServiceImpl implements ISupplierRatingService {

    private static final String TAG_NEW = "NEW";
    private static final String TAG_NORMAL = "NORMAL";

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private SupplierQualificationMapper qualificationMapper;

    @Autowired
    private SupplierProductMapper productMapper;

    @Autowired
    private SupplierRatingMapper ratingMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SupplierRating recalculate(Long supplierId) {
        Supplier supplier = supplierMapper.loadById(supplierId);
        if (supplier == null) {
            throw new RuntimeException("供应商不存在");
        }
        List<SupplierQualification> qualifications = qualificationMapper.listBySupplierId(supplierId);
        List<SupplierProduct> products = productMapper.listBySupplierId(supplierId);

        boolean hasLicense = false;
        boolean hasIso = false;
        boolean hasOther = false;
        int withDate = 0;
        int valid = 0;
        String licenseCertNo = null;
        LocalDate today = LocalDate.now();
        for (SupplierQualification qualification : qualifications) {
            String type = qualification.getQualType() == null ? "" : qualification.getQualType();
            if ("BUSINESS_LICENSE".equals(type)) {
                hasLicense = true;
                licenseCertNo = qualification.getCertNo();
            } else if ("ISO9001".equals(type)) {
                hasIso = true;
            } else {
                hasOther = true;
            }
            if (qualification.getValidUntil() != null) {
                withDate++;
                if (!qualification.getValidUntil().isBefore(today)) {
                    valid++;
                }
            }
        }

        int docsScore = (hasLicense ? 20 : 0) + (hasIso ? 12 : 0) + (hasOther ? 8 : 0);
        docsScore = Math.min(40, docsScore);
        int validityScore = withDate == 0 ? 0 : BigDecimal.valueOf(20.0 * valid / withDate)
                .setScale(0, RoundingMode.HALF_UP).intValue();

        int consistencyScore = 0;
        if (hasLicense) {
            boolean sameCode = licenseCertNo != null && supplier.getUnifiedCreditCode() != null
                    && licenseCertNo.equalsIgnoreCase(supplier.getUnifiedCreditCode());
            consistencyScore = sameCode ? 20 : 10;
        }

        Set<Long> categoryIds = new HashSet<>();
        for (SupplierProduct product : products) {
            if (product.getCategoryId() != null) {
                categoryIds.add(product.getCategoryId());
            }
        }
        int catalogScore = categoryIds.isEmpty() ? 0 : (categoryIds.size() == 1 ? 10 : 20);

        int qualificationScore = docsScore + validityScore + consistencyScore + catalogScore;

        int tradeCount = defaultZero(ratingMapper.countTradeRecords(supplierId));
        BigDecimal performanceScore = null;
        String tag;
        BigDecimal totalScore;
        if (tradeCount >= 3) {
            int onTime = defaultZero(ratingMapper.countTradeByType(supplierId, "ON_TIME"));
            int delay = defaultZero(ratingMapper.countTradeByType(supplierId, "DELAY"));
            int qualityFail = defaultZero(ratingMapper.countTradeByType(supplierId, "QUALITY_FAIL"));
            int delivered = onTime + delay;
            BigDecimal onTimeRatio = delivered == 0 ? BigDecimal.ONE
                    : BigDecimal.valueOf(onTime).divide(BigDecimal.valueOf(delivered), 4, RoundingMode.HALF_UP);
            BigDecimal qualityRatio = BigDecimal.ONE.subtract(
                    BigDecimal.valueOf(qualityFail).divide(BigDecimal.valueOf(tradeCount), 4, RoundingMode.HALF_UP));
            if (qualityRatio.signum() < 0) {
                qualityRatio = BigDecimal.ZERO;
            }
            performanceScore = onTimeRatio.multiply(BigDecimal.valueOf(0.6))
                    .add(qualityRatio.multiply(BigDecimal.valueOf(0.4)))
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(2, RoundingMode.HALF_UP);
            totalScore = performanceScore.multiply(BigDecimal.valueOf(0.6))
                    .add(BigDecimal.valueOf(qualificationScore).multiply(BigDecimal.valueOf(0.4)))
                    .setScale(2, RoundingMode.HALF_UP);
            tag = TAG_NORMAL;
        } else {
            // 冷启动：交易记录不足 3 条不硬算履约分
            totalScore = BigDecimal.valueOf(qualificationScore).setScale(2, RoundingMode.HALF_UP);
            tag = TAG_NEW;
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("docs", docsScore);
        detail.put("validity", validityScore);
        detail.put("consistency", consistencyScore);
        detail.put("catalog", catalogScore);
        detail.put("qualificationScore", qualificationScore);
        detail.put("performanceScore", performanceScore);
        detail.put("tradeCount", tradeCount);
        detail.put("tag", tag);
        detail.put("hasBusinessLicense", hasLicense);
        detail.put("hasIso9001", hasIso);
        detail.put("categoryCount", categoryIds.size());

        SupplierRating rating = new SupplierRating();
        rating.setId(IdUtil.getSnowflakeNextId());
        rating.setSupplierId(supplierId);
        rating.setQualificationScore(BigDecimal.valueOf(qualificationScore).setScale(2, RoundingMode.HALF_UP));
        rating.setPerformanceScore(performanceScore);
        rating.setTotalScore(totalScore);
        rating.setTag(tag);
        rating.setDetail(toJson(detail));
        rating.setCalculatedAt(LocalDateTime.now());
        ratingMapper.save(rating);

        supplierMapper.updateRating(supplierId, totalScore, tag);
        return rating;
    }

    @Override
    public SupplierRating latest(Long supplierId) {
        return ratingMapper.loadLatestBySupplierId(supplierId);
    }

    @Override
    public List<SupplierRating> history(Long supplierId) {
        return ratingMapper.listBySupplierId(supplierId);
    }

    private int defaultZero(Integer value) {
        return value == null ? 0 : value;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return null;
        }
    }
}
