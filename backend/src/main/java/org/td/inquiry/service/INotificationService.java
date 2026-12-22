package org.td.inquiry.service;

import org.td.basic.util.PageData;
import org.td.inquiry.domain.NotificationLog;
import org.td.inquiry.query.NotificationQuery;

public interface INotificationService {

    /**
     * 渲染并发送询价邀请邮件（本机未开 SMTP 时只落 notification_log + 预览正文）。
     */
    void sendInquiryInvite(Long inquiryId, Long supplierId);

    /**
     * 订单相关邮件：PO_SEND（含确认链接）/ PO_REMIND（4 小时提醒）/ PO_CLOSE（超时关闭通知）。
     * 发送失败只记失败日志，不阻断订单状态流转。
     */
    void sendPoMail(Long poId, String bizType);

    /**
     * 供应商入驻申请提交成功后发送受理回执，告知将在 3~5 个工作日内审核并答复。
     */
    void sendSupplierApplyReceived(Long applicationId);

    /**
     * 供应商入驻申请审核通过后发送通知，告知已启用并可接收询价与采购订单。
     */
    void sendSupplierApplyApproved(Long applicationId, String reviewComment);

    /**
     * 通知正文预览（存 Redis 7 天）。
     */
    String previewBody(Long logId);

    PageData<NotificationLog> queryPage(NotificationQuery query);
}
