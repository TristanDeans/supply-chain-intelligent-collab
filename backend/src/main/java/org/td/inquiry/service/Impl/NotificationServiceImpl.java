package org.td.inquiry.service.Impl;

import cn.hutool.core.util.IdUtil;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.td.basic.util.PageData;
import org.td.demand.domain.DemandItem;
import org.td.demand.domain.ProcurementDemand;
import org.td.demand.mapper.DemandItemMapper;
import org.td.demand.mapper.ProcurementDemandMapper;
import org.td.inquiry.domain.Inquiry;
import org.td.inquiry.domain.NotificationLog;
import org.td.inquiry.mapper.InquiryMapper;
import org.td.inquiry.mapper.NotificationLogMapper;
import org.td.inquiry.query.NotificationQuery;
import org.td.inquiry.service.IAccessTokenService;
import org.td.inquiry.service.INotificationService;
import org.td.order.domain.PoItem;
import org.td.order.domain.PurchaseOrder;
import org.td.order.mapper.PoItemMapper;
import org.td.order.mapper.PurchaseOrderMapper;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierApplication;
import org.td.supplier.mapper.SupplierApplicationMapper;
import org.td.supplier.mapper.SupplierMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class NotificationServiceImpl implements INotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String BODY_PREFIX = "linkshu:notification:body:";

    @Autowired
    private InquiryMapper inquiryMapper;

    @Autowired
    private ProcurementDemandMapper demandMapper;

    @Autowired
    private DemandItemMapper demandItemMapper;

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private SupplierApplicationMapper supplierApplicationMapper;

    @Autowired
    private NotificationLogMapper notificationLogMapper;

    @Autowired
    private IAccessTokenService accessTokenService;

    @Autowired
    private PurchaseOrderMapper purchaseOrderMapper;

    @Autowired
    private PoItemMapper poItemMapper;

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired(required = false)
    private JavaMailSender javaMailSender;

    @Value("${td.mail.enabled}")
    private boolean mailEnabled;

    @Value("${td.mail.from}")
    private String mailFrom;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sendInquiryInvite(Long inquiryId, Long supplierId) {
        Inquiry inquiry = inquiryMapper.loadById(inquiryId);
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        Supplier supplier = supplierMapper.loadById(supplierId);
        if (supplier == null) {
            throw new RuntimeException("供应商不存在");
        }
        if (supplier.getContactEmail() == null || supplier.getContactEmail().isBlank()) {
            throw new RuntimeException("供应商未维护联系邮箱");
        }
        ProcurementDemand demand = demandMapper.loadById(inquiry.getDemandId());
        List<DemandItem> items = demandItemMapper.listByDemandId(inquiry.getDemandId());
        String rawToken = accessTokenService.ensureQuoteToken(inquiryId, supplierId);
        String quoteUrl = accessTokenService.quoteUrl(rawToken);

        String subject = "【链枢】询价单 " + inquiry.getInquiryNo() + " 请报价（截止 "
                + inquiry.getDeadline().format(DATE_TIME) + "）";
        String html = renderHtml(inquiry, demand, items, supplier, quoteUrl);

        NotificationLog notificationLog = new NotificationLog();
        notificationLog.setId(IdUtil.getSnowflakeNextId());
        notificationLog.setBizType("INQUIRY_SEND");
        notificationLog.setBizId(inquiryId);
        notificationLog.setChannel("EMAIL");
        notificationLog.setRecipient(supplier.getContactEmail());
        notificationLog.setTemplate("INQUIRY_INVITE");
        notificationLog.setSubject(subject);
        notificationLog.setStatus("PENDING");
        notificationLog.setRetryCount(0);
        notificationLogMapper.save(notificationLog);

        try {
            if (mailEnabled && javaMailSender != null) {
                MimeMessage message = javaMailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
                helper.setFrom(mailFrom);
                helper.setTo(supplier.getContactEmail());
                helper.setSubject(subject);
                helper.setText(html, true);
                javaMailSender.send(message);
            } else {
                log.info("邮件未真实发送（td.mail.enabled=false）：{} -> {}", subject, supplier.getContactEmail());
            }
            notificationLog.setStatus("SENT");
            notificationLog.setSentAt(LocalDateTime.now());
            notificationLogMapper.update(notificationLog);
            stringRedisTemplate.opsForValue().set(BODY_PREFIX + notificationLog.getId(), html, Duration.ofDays(7));
        } catch (Exception e) {
            notificationLog.setStatus("FAILED");
            notificationLog.setErrorMsg(truncate(e.getMessage()));
            notificationLogMapper.update(notificationLog);
            throw new RuntimeException("询价邮件发送失败：" + e.getMessage());
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void sendSupplierApplyReceived(Long applicationId) {
        SupplierApplication application = supplierApplicationMapper.loadById(applicationId);
        if (application == null) {
            log.warn("入驻受理邮件跳过：申请不存在 applicationId={}", applicationId);
            return;
        }
        Supplier supplier = supplierMapper.loadById(application.getSupplierId());
        if (supplier == null || supplier.getContactEmail() == null || supplier.getContactEmail().isBlank()) {
            log.warn("入驻受理邮件跳过：供应商或联系邮箱不存在 applicationId={}", applicationId);
            return;
        }
        String subject = "【链枢】入驻申请已提交成功，等待审核（" + supplier.getCode() + "）";
        String html = renderSupplierApplyReceived(application, supplier);
        deliverSupplierMail(application, supplier.getContactEmail(), "SUPPLIER_APPLY_RECEIVED", subject, html);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void sendSupplierApplyApproved(Long applicationId, String reviewComment) {
        SupplierApplication application = supplierApplicationMapper.loadById(applicationId);
        if (application == null || !"APPROVED".equals(application.getStatus())) {
            log.warn("入驻通过邮件跳过：申请不存在或尚未通过 applicationId={}", applicationId);
            return;
        }
        Supplier supplier = supplierMapper.loadById(application.getSupplierId());
        if (supplier == null || supplier.getContactEmail() == null || supplier.getContactEmail().isBlank()) {
            log.warn("入驻通过邮件跳过：供应商或联系邮箱不存在 applicationId={}", applicationId);
            return;
        }
        String subject = "【链枢】入驻申请已通过审核（" + supplier.getCode() + "）";
        String html = renderSupplierApplyApproved(application, supplier, reviewComment);
        deliverSupplierMail(application, supplier.getContactEmail(), "SUPPLIER_APPLY_APPROVED", subject, html);
    }

    /**
     * 供应商入驻类邮件统一落 notification_log 并缓存正文供后台预览；发送失败只记 FAILED，不影响已提交的申请/审核。
     */
    private void deliverSupplierMail(SupplierApplication application, String recipient, String bizType,
                                     String subject, String html) {
        NotificationLog notificationLog = new NotificationLog();
        notificationLog.setId(IdUtil.getSnowflakeNextId());
        notificationLog.setBizType(bizType);
        notificationLog.setBizId(application.getId());
        notificationLog.setChannel("EMAIL");
        notificationLog.setRecipient(recipient);
        notificationLog.setTemplate(bizType);
        notificationLog.setSubject(subject);
        notificationLog.setStatus("PENDING");
        notificationLog.setRetryCount(0);
        notificationLogMapper.save(notificationLog);

        try {
            if (mailEnabled && javaMailSender != null) {
                MimeMessage message = javaMailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
                helper.setFrom(mailFrom);
                helper.setTo(recipient);
                helper.setSubject(subject);
                helper.setText(html, true);
                javaMailSender.send(message);
                notificationLog.setStatus("SENT");
                notificationLog.setSentAt(LocalDateTime.now());
            } else {
                log.info("邮件未真实发送（td.mail.enabled=false），仅生成预览：{} -> {}", subject, recipient);
                notificationLog.setStatus("SKIPPED");
            }
            notificationLogMapper.update(notificationLog);
        } catch (Exception e) {
            notificationLog.setStatus("FAILED");
            notificationLog.setErrorMsg(truncate(e.getMessage()));
            notificationLogMapper.update(notificationLog);
            log.warn("供应商入驻邮件发送失败：bizType={}, applicationId={}, recipient={}, error={}",
                    bizType, application.getId(), recipient, e.getMessage());
        }
        try {
            stringRedisTemplate.opsForValue().set(BODY_PREFIX + notificationLog.getId(), html, Duration.ofDays(7));
        } catch (Exception e) {
            log.warn("缓存通知正文失败：logId={}，{}", notificationLog.getId(), e.getMessage());
        }
    }

    private String renderSupplierApplyReceived(SupplierApplication application, Supplier supplier) {
        String greeting = supplier.getContactName() == null || supplier.getContactName().isBlank()
                ? "供应商代表" : supplier.getContactName();
        String submittedAt = application.getCreatedAt() == null ? "" : application.getCreatedAt().format(DATE_TIME);
        StringBuilder b = new StringBuilder();
        b.append("<div style=\"font-family:Arial,'Microsoft YaHei',sans-serif;font-size:14px;line-height:1.8;color:#222;max-width:640px\">");
        b.append("<h2 style=\"color:#1f6feb;font-size:20px;margin:0 0 14px\">链枢 · 供应商入驻申请已受理</h2>");
        b.append("<p>").append(escape(greeting)).append("，您好：</p>");
        b.append("<p>贵司「<b>").append(escape(supplier.getName())).append("</b>」提交的供应商入驻申请已提交成功，感谢您的信任与支持。</p>");
        b.append("<table cellspacing=\"0\" cellpadding=\"6\" style=\"border-collapse:collapse;border:1px solid #e5e7eb;width:100%\">");
        b.append("<tr><td style=\"color:#666;width:120px\">供应商编号</td><td><b>").append(escape(supplier.getCode())).append("</b></td></tr>");
        b.append("<tr><td style=\"color:#666\">申请编号</td><td>").append(application.getId()).append("</td></tr>");
        b.append("<tr><td style=\"color:#666\">提交时间</td><td>").append(escape(submittedAt)).append("</td></tr>");
        b.append("<tr><td style=\"color:#666\">当前状态</td><td><b style=\"color:#d48806\">待审核</b></td></tr>");
        b.append("</table>");
        b.append("<p style=\"margin:16px 0;padding:12px 14px;background:#f0f7ff;border-left:4px solid #1f6feb\">审核时效：我们将在 <b>3~5 个工作日</b>内完成资料审核并通过邮件答复结果，请留意本邮箱通知。</p>");
        b.append("<p>审核期间请保持联系电话畅通；如需补充资质材料，平台可能通过您登记的联系方式与您沟通。</p>");
        b.append("<p style=\"color:#888;font-size:12px;margin-top:20px\">本邮件由链枢供应链平台系统自动发送，请勿直接回复。</p>");
        b.append("</div>");
        return b.toString();
    }

    private String renderSupplierApplyApproved(SupplierApplication application, Supplier supplier, String reviewComment) {
        String greeting = supplier.getContactName() == null || supplier.getContactName().isBlank()
                ? "供应商代表" : supplier.getContactName();
        String reviewedAt = application.getReviewedAt() == null ? "" : application.getReviewedAt().format(DATE_TIME);
        StringBuilder b = new StringBuilder();
        b.append("<div style=\"font-family:Arial,'Microsoft YaHei',sans-serif;font-size:14px;line-height:1.8;color:#222;max-width:640px\">");
        b.append("<h2 style=\"color:#1f6feb;font-size:20px;margin:0 0 14px\">链枢 · 供应商入驻申请已通过</h2>");
        b.append("<p>").append(escape(greeting)).append("，您好：</p>");
        b.append("<p>恭喜！贵司「<b>").append(escape(supplier.getName())).append("</b>」的供应商入驻申请已通过审核，正式成为链枢供应链平台供应商，账号状态已启用。</p>");
        b.append("<table cellspacing=\"0\" cellpadding=\"6\" style=\"border-collapse:collapse;border:1px solid #e5e7eb;width:100%\">");
        b.append("<tr><td style=\"color:#666;width:120px\">供应商编号</td><td><b>").append(escape(supplier.getCode())).append("</b></td></tr>");
        b.append("<tr><td style=\"color:#666\">申请编号</td><td>").append(application.getId()).append("</td></tr>");
        b.append("<tr><td style=\"color:#666\">审核时间</td><td>").append(escape(reviewedAt)).append("</td></tr>");
        b.append("<tr><td style=\"color:#666\">审核结果</td><td><b style=\"color:#389e0d\">已通过 · 已启用</b></td></tr>");
        if (reviewComment != null && !reviewComment.isBlank()) {
            b.append("<tr><td style=\"color:#666\">审核说明</td><td>").append(escape(reviewComment.trim())).append("</td></tr>");
        }
        b.append("</table>");
        b.append("<p style=\"margin-top:16px\"><b>接下来您可以：</b></p>");
        b.append("<p>1. 通过登记邮箱 <b>").append(escape(supplier.getContactEmail())).append("</b> 接收平台发送的询价邀请与采购订单邮件，请及时打开邮件中的专属链接报价或确认订单。<br/>");
        b.append("2. 在报价时填写有竞争力的价格、交货周期、质量与履约信息，平台将按六维模型进行比选。<br/>");
        b.append("3. 如联系人、邮箱或资质材料发生变更，请及时联系平台运营人员更新。</p>");
        b.append("<p>感谢您的配合，期待与贵司开展长期合作。</p>");
        b.append("<p style=\"color:#888;font-size:12px;margin-top:20px\">本邮件由链枢供应链平台系统自动发送，请勿直接回复。</p>");
        b.append("</div>");
        return b.toString();
    }

    @Override
    public String previewBody(Long logId) {
        return stringRedisTemplate.opsForValue().get(BODY_PREFIX + logId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sendPoMail(Long poId, String bizType) {
        PurchaseOrder order = purchaseOrderMapper.loadById(poId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        Supplier supplier = supplierMapper.loadById(order.getSupplierId());
        if (supplier == null || supplier.getContactEmail() == null || supplier.getContactEmail().isBlank()) {
            log.warn("供应商未维护邮箱，跳过订单邮件：poId={}", poId);
            return;
        }
        List<PoItem> items = poItemMapper.listByPoId(poId);
        String subject;
        String html;
        if ("PO_CLOSE".equals(bizType)) {
            subject = "【链枢】订单 " + order.getPoNo() + " 已关闭";
            html = renderPoClose(order, supplier);
        } else {
            String rawToken = accessTokenService.issuePoToken(order.getId(), order.getSupplierId());
            String poUrl = accessTokenService.poUrl(rawToken);
            boolean remind = "PO_REMIND".equals(bizType);
            subject = (remind ? "【链枢】订单 " + order.getPoNo() + " 待确认提醒（"
                    : "【链枢】采购订单 " + order.getPoNo() + " 请确认（")
                    + order.getConfirmDeadline().format(DATE_TIME) + " 截止）";
            html = renderPoBody(order, supplier, items, poUrl, remind);
        }

        NotificationLog notificationLog = new NotificationLog();
        notificationLog.setId(IdUtil.getSnowflakeNextId());
        notificationLog.setBizType(bizType);
        notificationLog.setBizId(poId);
        notificationLog.setChannel("EMAIL");
        notificationLog.setRecipient(supplier.getContactEmail());
        notificationLog.setTemplate(bizType);
        notificationLog.setSubject(subject);
        notificationLog.setStatus("PENDING");
        notificationLog.setRetryCount(0);
        notificationLogMapper.save(notificationLog);

        try {
            if (mailEnabled && javaMailSender != null) {
                MimeMessage message = javaMailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
                helper.setFrom(mailFrom);
                helper.setTo(supplier.getContactEmail());
                helper.setSubject(subject);
                helper.setText(html, true);
                javaMailSender.send(message);
            } else {
                log.info("邮件未真实发送（td.mail.enabled=false）：{} -> {}", subject, supplier.getContactEmail());
            }
            notificationLog.setStatus("SENT");
            notificationLog.setSentAt(LocalDateTime.now());
            notificationLogMapper.update(notificationLog);
            stringRedisTemplate.opsForValue().set(BODY_PREFIX + notificationLog.getId(), html, Duration.ofDays(7));
        } catch (Exception e) {
            notificationLog.setStatus("FAILED");
            notificationLog.setErrorMsg(truncate(e.getMessage()));
            notificationLogMapper.update(notificationLog);
            log.warn("订单邮件发送失败：poId={}, bizType={}", poId, bizType, e);
        }
    }

    private String renderPoBody(PurchaseOrder order, Supplier supplier, List<PoItem> items,
                                String poUrl, boolean remind) {
        StringBuilder builder = new StringBuilder();
        builder.append("<div style=\"font-family:Arial,'Microsoft YaHei',sans-serif;font-size:14px;color:#222\">");
        builder.append("<p>").append(escape(supplier.getContactName() == null ? "供应商" : supplier.getContactName()))
                .append("，您好：</p>");
        if (remind) {
            builder.append("<p style=\"color:#d4380d\">订单 <b>").append(order.getPoNo())
                    .append("</b> 尚未确认，请尽快在 ")
                    .append(order.getConfirmDeadline().format(DATE_TIME))
                    .append(" 前处理，超时订单将自动作废。</p>");
        } else {
            builder.append("<p>链枢供应链平台向贵司下达采购订单 <b>").append(order.getPoNo())
                    .append("</b>，请在 <b>").append(order.getConfirmDeadline().format(DATE_TIME))
                    .append("</b> 前确认（接受 / 拒绝 / 申请改期）。</p>");
        }
        builder.append("<table border=\"1\" cellspacing=\"0\" cellpadding=\"6\" style=\"border-collapse:collapse;border-color:#ddd\">")
                .append("<tr style=\"background:#f5f7fa\"><th>物料</th><th>规格</th><th>数量</th><th>单位</th><th>单价</th><th>小计</th></tr>");
        for (PoItem item : items) {
            builder.append("<tr><td>").append(escape(item.getMaterialName())).append("</td><td>")
                    .append(escape(nullToEmpty(item.getSpec()))).append("</td><td>")
                    .append(formatQty(item.getQuantity())).append("</td><td>")
                    .append(escape(nullToEmpty(item.getUnit()))).append("</td><td>")
                    .append(item.getUnitPrice().toPlainString()).append("</td><td>")
                    .append(item.getLineTotal().toPlainString()).append("</td></tr>");
        }
        builder.append("</table>");
        builder.append("<p>订单总额：<b>").append(order.getTotalAmount().toPlainString()).append(" 元</b>")
                .append("；收货地址：").append(escape(shipToAddress(order.getShipTo())))
                .append("；付款条件：").append(escape(nullToEmpty(order.getPaymentTerms()))).append("</p>");
        builder.append("<p style=\"margin:18px 0\"><a href=\"").append(poUrl)
                .append("\" style=\"background:#1f6feb;color:#fff;padding:10px 18px;text-decoration:none;border-radius:4px\">打开订单页</a></p>");
        builder.append("<p style=\"color:#666;font-size:12px\">链接 12 小时内有效，本邮件由系统自动生成。</p>");
        builder.append("</div>");
        return builder.toString();
    }

    private String renderPoClose(PurchaseOrder order, Supplier supplier) {
        return "<div style=\"font-family:Arial,'Microsoft YaHei',sans-serif;font-size:14px;color:#222\">"
                + "<p>" + escape(supplier.getContactName() == null ? "供应商" : supplier.getContactName()) + "，您好：</p>"
                + "<p>订单 <b>" + order.getPoNo() + "</b> 因超过确认时限已自动关闭，确认链接已失效。</p>"
                + "<p>如需继续合作，请联系采购员重新下单。本邮件由系统自动生成。</p></div>";
    }

    private String shipToAddress(String shipToJson) {
        if (shipToJson == null || shipToJson.isBlank()) {
            return "";
        }
        try {
            com.fasterxml.jackson.databind.JsonNode node = objectMapper.readTree(shipToJson);
            return node.path("address").asText("");
        } catch (Exception e) {
            return "";
        }
    }

    @Override
    public PageData<NotificationLog> queryPage(NotificationQuery query) {
        Integer total = notificationLogMapper.queryCount(query);
        if (total == null || total == 0) {
            return new PageData<>();
        }
        return new PageData<>(total, notificationLogMapper.queryData(query));
    }

    private String renderHtml(Inquiry inquiry, ProcurementDemand demand, List<DemandItem> items,
                              Supplier supplier, String quoteUrl) {
        StringBuilder builder = new StringBuilder();
        builder.append("<div style=\"font-family:Arial,'Microsoft YaHei',sans-serif;font-size:14px;color:#222\">");
        builder.append("<p>").append(escape(supplier.getContactName() == null ? "供应商" : supplier.getContactName()))
                .append("，您好：</p>");
        builder.append("<p>链枢供应链平台向贵司发起询价，询价单号 <b>").append(inquiry.getInquiryNo())
                .append("</b>，请于 <b>").append(inquiry.getDeadline().format(DATE_TIME))
                .append("</b> 前通过下方链接报价（截止前可修改，以最后一次提交为准）。</p>");
        if (demand != null) {
            builder.append("<p>需求单号：").append(escape(demand.getDemandNo()))
                    .append("；收货地址：").append(escape(nullToEmpty(demand.getDeliveryAddress())))
                    .append("；期望到货：").append(demand.getExpectedDeliveryDate() == null ? "未指定"
                            : demand.getExpectedDeliveryDate().toString()).append("</p>");
        }
        builder.append("<table border=\"1\" cellspacing=\"0\" cellpadding=\"6\" style=\"border-collapse:collapse;border-color:#ddd\">")
                .append("<tr style=\"background:#f5f7fa\"><th>物料</th><th>规格</th><th>数量</th><th>单位</th></tr>");
        for (DemandItem item : items) {
            builder.append("<tr><td>").append(escape(item.getMaterialName())).append("</td><td>")
                    .append(escape(nullToEmpty(item.getSpec()))).append("</td><td>")
                    .append(formatQty(item.getQuantity())).append("</td><td>")
                    .append(escape(nullToEmpty(item.getUnit()))).append("</td></tr>");
        }
        builder.append("</table>");
        builder.append("<p style=\"margin:18px 0\"><a href=\"").append(quoteUrl)
                .append("\" style=\"background:#1f6feb;color:#fff;padding:10px 18px;text-decoration:none;border-radius:4px\">打开报价页</a></p>");
        builder.append("<p style=\"color:#666;font-size:12px\">链接 72 小时内有效。本邮件由系统自动生成，请勿直接回复。</p>");
        builder.append("</div>");
        return builder.toString();
    }

    private String formatQty(BigDecimal quantity) {
        return quantity == null ? "-" : quantity.stripTrailingZeros().toPlainString();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String truncate(String value) {
        if (value == null) {
            return "发送失败";
        }
        return value.length() > 480 ? value.substring(0, 480) : value;
    }
}
