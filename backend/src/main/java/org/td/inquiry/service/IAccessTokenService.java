package org.td.inquiry.service;

import org.td.inquiry.domain.AccessToken;

public interface IAccessTokenService {

    /**
     * 取该询价-供应商的报价链接 token；缓存失效则重新签发（默认 72 小时）。
     */
    String ensureQuoteToken(Long inquiryId, Long supplierId);

    /**
     * 缓存的报价链接地址（完整 URL），没有缓存返回 null。
     */
    String cachedQuoteUrl(Long inquiryId, Long supplierId);

    /**
     * 用明文 token 拼完整的公开页地址。
     */
    String quoteUrl(String rawToken);

    /**
     * 校验公开报价 token，返回库里的凭据记录（含 supplierId）。
     */
    AccessToken validateQuoteToken(String rawToken);

    void revokeByInquiry(Long inquiryId);

    /**
     * 签发订单确认链接（12 小时有效），每次发送都会先作废旧链接。
     */
    String issuePoToken(Long poId, Long supplierId);

    /**
     * 订单确认链接地址。
     */
    String poUrl(String rawToken);

    /**
     * 校验订单确认 token。
     */
    AccessToken validatePoToken(String rawToken);

    void revokeByPo(Long poId);

    void touchVisit(Long tokenId);

    void touchSubmit(Long tokenId);
}
