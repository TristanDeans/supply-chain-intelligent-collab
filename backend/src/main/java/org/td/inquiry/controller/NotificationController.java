package org.td.inquiry.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.NoPermission;
import org.td.basic.util.PageData;
import org.td.inquiry.domain.NotificationLog;
import org.td.inquiry.query.NotificationQuery;
import org.td.inquiry.service.INotificationService;
import org.td.util.AjaxResult;

@Tag(name = "通知记录")
@RestController
@RequestMapping("/api/notifications")
@NoPermission("通知记录只要求登录")
public class NotificationController {

    @Autowired
    private INotificationService notificationService;

    @Operation(summary = "通知记录分页")
    @GetMapping("/page")
    public AjaxResult<PageData<NotificationLog>> page(NotificationQuery query) {
        try {
            return AjaxResult.success(notificationService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "邮件正文预览（演示环境未开 SMTP 时用）")
    @GetMapping("/{id}/preview")
    public AjaxResult<String> preview(@PathVariable Long id) {
        try {
            String body = notificationService.previewBody(id);
            if (body == null) {
                return AjaxResult.error("正文已过期或不存在");
            }
            return AjaxResult.success(body);
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }
}
