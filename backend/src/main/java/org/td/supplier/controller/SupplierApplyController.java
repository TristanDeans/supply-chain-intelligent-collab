package org.td.supplier.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.td.auth.annotation.NoLogin;
import org.td.auth.annotation.RequiresPerm;
import org.td.basic.util.PageData;
import org.td.supplier.domain.SupplierApplication;
import org.td.supplier.dto.SupplierApplyRequest;
import org.td.supplier.dto.SupplierDetailVO;
import org.td.supplier.query.SupplierApplicationQuery;
import org.td.supplier.service.ISupplierApplyService;
import org.td.util.AjaxResult;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "供应商注册申请")
@RestController
@RequestMapping("/api")
public class SupplierApplyController {

    @Autowired
    private ISupplierApplyService applyService;

    @Autowired
    private ObjectMapper objectMapper;

    @Operation(summary = "供应商公开注册（免登录，multipart：payload JSON + files）")
    @NoLogin
    @PostMapping(value = "/public/supplier/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AjaxResult<Map<String, Object>> apply(@RequestParam("payload") String payload,
                                                 @RequestParam(value = "files", required = false) List<MultipartFile> files) {
        try {
            SupplierApplyRequest request = objectMapper.readValue(payload, SupplierApplyRequest.class);
            SupplierApplication application = applyService.apply(request, files);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("applicationId", String.valueOf(application.getId()));
            data.put("supplierId", String.valueOf(application.getSupplierId()));
            data.put("status", application.getStatus());
            return AjaxResult.success("提交成功，请等待审核", data);
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (JsonProcessingException e) {
            return AjaxResult.error("申请数据格式有误：MOQ、参考价请填数字（如 20000 或 2万），交期请填整数天数，日期请使用 YYYY-MM-DD 格式");
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "提交失败" : e.getMessage());
        }
    }

    @Operation(summary = "供应商申请分页（审核列表）")
    @RequiresPerm("supplier:audit")
    @GetMapping("/supplier-applications/page")
    public AjaxResult<PageData<SupplierApplication>> page(SupplierApplicationQuery query) {
        try {
            return AjaxResult.success(applyService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "供应商申请详情（审核）")
    @RequiresPerm("supplier:audit")
    @GetMapping("/supplier-applications/{id}")
    public AjaxResult<SupplierDetailVO> detail(@PathVariable Long id) {
        try {
            return AjaxResult.success(applyService.applicationDetail(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }
}
