package org.td.demand.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.RequiresPerm;
import org.td.basic.util.PageData;
import org.td.demand.domain.DemandItem;
import org.td.demand.domain.ProcurementDemand;
import org.td.demand.dto.DemandParseVO;
import org.td.demand.dto.DemandSaveRequest;
import org.td.demand.query.DemandQuery;
import org.td.demand.service.IDemandService;
import org.td.util.AjaxResult;

import java.util.List;

@Tag(name = "采购需求")
@RestController
@RequestMapping("/api/demands")
public class DemandController {

    @Autowired
    private IDemandService demandService;

    @Operation(summary = "需求分页")
    @RequiresPerm("demand:read")
    @GetMapping("/page")
    public AjaxResult<PageData<ProcurementDemand>> page(DemandQuery query) {
        try {
            return AjaxResult.success(demandService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "需求详情（含明细与解析结果）")
    @RequiresPerm("demand:read")
    @GetMapping("/{id}")
    public AjaxResult<ProcurementDemand> detail(@PathVariable Long id) {
        try {
            return AjaxResult.success(demandService.detail(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "新建需求（草稿）")
    @RequiresPerm("demand:create")
    @PostMapping
    public AjaxResult<Long> create(@RequestBody DemandSaveRequest request) {
        try {
            return AjaxResult.success(demandService.create(request));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "新建需求失败" : e.getMessage());
        }
    }

    @Operation(summary = "修改需求（原文/收货信息/明细）")
    @RequiresPerm("demand:create")
    @PutMapping("/{id}")
    public AjaxResult<Void> update(@PathVariable Long id, @RequestBody DemandSaveRequest request) {
        try {
            demandService.update(id, request);
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "修改需求失败" : e.getMessage());
        }
    }

    @Operation(summary = "手工调整明细")
    @RequiresPerm("demand:create")
    @PutMapping("/{id}/items")
    public AjaxResult<Void> updateItems(@PathVariable Long id, @RequestBody List<DemandItem> items) {
        try {
            demandService.replaceItems(id, items);
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "保存明细失败" : e.getMessage());
        }
    }

    @Operation(summary = "AI 解析需求原文")
    @RequiresPerm("demand:create")
    @PostMapping("/{id}/parse")
    public AjaxResult<DemandParseVO> parse(@PathVariable Long id) {
        try {
            return AjaxResult.success(demandService.parse(id));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "AI 解析失败" : e.getMessage());
        }
    }

    @Operation(summary = "取消需求")
    @RequiresPerm("demand:create")
    @PostMapping("/{id}/cancel")
    public AjaxResult<Void> cancel(@PathVariable Long id) {
        try {
            demandService.cancel(id);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "删除草稿")
    @RequiresPerm("demand:create")
    @DeleteMapping("/{id}")
    public AjaxResult<Void> delete(@PathVariable Long id) {
        try {
            demandService.delete(id);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }
}
