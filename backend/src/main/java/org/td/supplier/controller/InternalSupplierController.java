package org.td.supplier.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.InternalOnly;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierQualification;
import org.td.supplier.dto.SupplierCandidateVO;
import org.td.supplier.dto.SupplierProductVO;
import org.td.supplier.mapper.SupplierMapper;
import org.td.supplier.mapper.SupplierProductMapper;
import org.td.supplier.mapper.SupplierQualificationMapper;
import org.td.util.AjaxResult;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 给 AI 服务用的内部工具接口：只校验 X-Internal-Key，不要求用户 JWT。
 */
@Tag(name = "内部-供应商候选")
@RestController
@RequestMapping("/internal/suppliers")
@InternalOnly
public class InternalSupplierController {

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private SupplierProductMapper productMapper;

    @Autowired
    private SupplierQualificationMapper qualificationMapper;

    @Operation(summary = "候选供应商（结构化过滤）")
    @GetMapping("/candidates")
    public AjaxResult<List<SupplierCandidateVO>> candidates(
            @RequestParam(required = false) String categoryCodes,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "20") Integer limit) {
        try {
            int safeLimit = Math.min(Math.max(limit == null ? 20 : limit, 1), 100);
            List<String> codes = parseCodes(categoryCodes);
            List<String> keywords = parseKeywords(keyword);
            List<Supplier> suppliers = supplierMapper.searchCandidates(codes, keywords, safeLimit);
            if (suppliers.isEmpty()) {
                return AjaxResult.success(new ArrayList<>());
            }
            List<Long> ids = suppliers.stream().map(Supplier::getId).collect(Collectors.toList());
            Map<Long, List<SupplierProductVO>> productMap = productMapper.listWithCategoryBySupplierIds(ids)
                    .stream()
                    .collect(Collectors.groupingBy(SupplierProductVO::getSupplierId));
            Map<Long, List<SupplierQualification>> qualificationMap = qualificationMapper.listBySupplierIds(ids)
                    .stream()
                    .collect(Collectors.groupingBy(SupplierQualification::getSupplierId));

            List<SupplierCandidateVO> result = new ArrayList<>();
            for (Supplier supplier : suppliers) {
                SupplierCandidateVO vo = new SupplierCandidateVO();
                vo.setId(supplier.getId());
                vo.setCode(supplier.getCode());
                vo.setName(supplier.getName());
                vo.setStatus(supplier.getStatus());
                vo.setRatingTotal(supplier.getRatingTotal());
                vo.setRatingTag(supplier.getRatingTag());
                vo.setProvince(supplier.getProvince());
                vo.setCity(supplier.getCity());
                vo.setRegion(joinRegion(supplier.getProvince(), supplier.getCity()));
                vo.setProducts(productMap.getOrDefault(supplier.getId(), Collections.emptyList()));
                vo.setQualifications(qualificationMap.getOrDefault(supplier.getId(), Collections.emptyList()));
                result.add(vo);
            }
            return AjaxResult.success(result);
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    private List<String> parseKeywords(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return Collections.emptyList();
        }
        List<String> tokens = new ArrayList<>();
        Matcher matcher = Pattern.compile("[A-Za-z0-9]+|[\\u4e00-\\u9fa5]+").matcher(keyword.trim());
        while (matcher.find() && tokens.size() < 6) {
            String token = matcher.group();
            if (!token.isEmpty() && !tokens.contains(token)) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private List<String> parseCodes(String categoryCodes) {
        if (categoryCodes == null || categoryCodes.isBlank()) {
            return new ArrayList<>();
        }
        return Arrays.stream(categoryCodes.split(","))
                .map(String::trim)
                .filter(code -> !code.isEmpty())
                .distinct()
                .collect(Collectors.toList());
    }

    private String joinRegion(String province, String city) {
        String left = province == null ? "" : province.trim();
        String right = city == null ? "" : city.trim();
        if (left.isEmpty()) {
            return right;
        }
        if (right.isEmpty() || left.equals(right)) {
            return left;
        }
        return left + right;
    }
}
