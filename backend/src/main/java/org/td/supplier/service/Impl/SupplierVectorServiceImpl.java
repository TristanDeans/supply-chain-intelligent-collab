package org.td.supplier.service.Impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.td.integration.client.AiClient;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierQualification;
import org.td.supplier.dto.SupplierProductVO;
import org.td.supplier.mapper.SupplierMapper;
import org.td.supplier.mapper.SupplierProductMapper;
import org.td.supplier.mapper.SupplierQualificationMapper;
import org.td.supplier.service.ISupplierVectorService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SupplierVectorServiceImpl implements ISupplierVectorService {

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private SupplierProductMapper productMapper;

    @Autowired
    private SupplierQualificationMapper qualificationMapper;

    @Autowired
    private AiClient aiClient;

    @Override
    public int sync(Long supplierId) {
        Supplier supplier = supplierMapper.loadById(supplierId);
        if (supplier == null) {
            throw new RuntimeException("供应商不存在");
        }

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("code", supplier.getCode());
        profile.put("name", supplier.getName());
        profile.put("scale", supplier.getScale());
        profile.put("region", joinRegion(supplier.getProvince(), supplier.getCity()));
        profile.put("address", supplier.getAddress());
        profile.put("contact_name", supplier.getContactName());
        profile.put("contact_phone", supplier.getContactPhone());
        profile.put("rating_total", supplier.getRatingTotal());
        profile.put("rating_tag", supplier.getRatingTag());
        profile.put("status", supplier.getStatus());

        List<SupplierProductVO> products = productMapper
                .listWithCategoryBySupplierIds(Collections.singletonList(supplierId));
        List<Map<String, Object>> productPayload = new ArrayList<>();
        for (SupplierProductVO product : products) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", product.getId());
            row.put("category_code", product.getCategoryCode());
            row.put("category_name", product.getCategoryName());
            row.put("material_name", product.getMaterialName());
            row.put("spec", product.getSpec());
            row.put("craft", product.getCraft());
            row.put("capacity", product.getCapacity());
            row.put("moq", product.getMoq());
            row.put("unit", product.getUnit());
            row.put("ref_price", product.getRefPrice());
            row.put("lead_time_days", product.getLeadTimeDays());
            productPayload.add(row);
        }

        List<SupplierQualification> qualifications = qualificationMapper.listBySupplierId(supplierId);
        List<Map<String, Object>> qualificationPayload = new ArrayList<>();
        for (SupplierQualification qualification : qualifications) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", qualification.getId());
            row.put("qual_type", qualification.getQualType());
            row.put("cert_no", qualification.getCertNo());
            row.put("issuer", qualification.getIssuer());
            row.put("valid_from", qualification.getValidFrom() == null ? null : qualification.getValidFrom().toString());
            row.put("valid_until", qualification.getValidUntil() == null ? null : qualification.getValidUntil().toString());
            row.put("verify_status", qualification.getVerifyStatus());
            qualificationPayload.add(row);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("profile", profile);
        payload.put("products", productPayload);
        payload.put("qualifications", qualificationPayload);
        JsonNode data = aiClient.syncSupplierKnowledge(supplierId, payload);
        return data.path("chunks").asInt(0);
    }

    @Override
    public void delete(Long supplierId) {
        aiClient.deleteSupplierKnowledge(supplierId);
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
