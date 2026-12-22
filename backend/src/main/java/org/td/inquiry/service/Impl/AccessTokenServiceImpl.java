package org.td.inquiry.service.Impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.inquiry.domain.AccessToken;
import org.td.inquiry.mapper.AccessTokenMapper;
import org.td.inquiry.service.IAccessTokenService;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class AccessTokenServiceImpl implements IAccessTokenService {

    private static final String CACHE_PREFIX = "linkshu:quote:token:";
    private static final String PO_CACHE_PREFIX = "linkshu:po:token:";

    @Autowired
    private AccessTokenMapper accessTokenMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Value("${td.public-base-url}")
    private String publicBaseUrl;

    @Value("${td.business.quote-token-hours:72}")
    private long quoteTokenHours;

    @Value("${td.business.po-confirm-hours:12}")
    private long poConfirmHours;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String ensureQuoteToken(Long inquiryId, Long supplierId) {
        String cacheKey = CACHE_PREFIX + inquiryId + ":" + supplierId;
        String cached = stringRedisTemplate.opsForValue().get(cacheKey);
        if (cached != null && !cached.isBlank()) {
            return cached;
        }
        String rawToken = UUID.randomUUID().toString().replace("-", "");
        AccessToken token = new AccessToken();
        token.setId(IdUtil.getSnowflakeNextId());
        token.setScope("QUOTE");
        token.setTokenHash(DigestUtil.sha256Hex(rawToken));
        token.setInquiryId(inquiryId);
        token.setSupplierId(supplierId);
        token.setExpiresAt(LocalDateTime.now().plusHours(quoteTokenHours));
        accessTokenMapper.save(token);
        stringRedisTemplate.opsForValue().set(cacheKey, rawToken, Duration.ofHours(quoteTokenHours));
        return rawToken;
    }

    @Override
    public AccessToken validateQuoteToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("报价链接无效");
        }
        AccessToken token = accessTokenMapper.loadByHash(DigestUtil.sha256Hex(rawToken.trim()));
        if (token == null || !"QUOTE".equals(token.getScope())) {
            throw new IllegalArgumentException("报价链接无效或已被替换");
        }
        if (token.getRevokedAt() != null) {
            throw new IllegalArgumentException("报价链接已失效");
        }
        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("报价链接已过期，请联系采购员重新发送");
        }
        return token;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revokeByInquiry(Long inquiryId) {
        accessTokenMapper.revokeByInquiry(inquiryId, LocalDateTime.now());
    }

    @Override
    public void touchVisit(Long tokenId) {
        accessTokenMapper.incrementVisit(tokenId, LocalDateTime.now());
    }

    @Override
    public void touchSubmit(Long tokenId) {
        accessTokenMapper.updateLastSubmit(tokenId, LocalDateTime.now());
    }

    @Override
    public String cachedQuoteUrl(Long inquiryId, Long supplierId) {
        String cached = stringRedisTemplate.opsForValue().get(CACHE_PREFIX + inquiryId + ":" + supplierId);
        return cached == null || cached.isBlank() ? null : quoteUrl(cached);
    }

    @Override
    public String quoteUrl(String rawToken) {
        return publicBaseUrl + "/quote/" + rawToken;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String issuePoToken(Long poId, Long supplierId) {
        accessTokenMapper.revokeByPo(poId, LocalDateTime.now());
        String rawToken = UUID.randomUUID().toString().replace("-", "");
        AccessToken token = new AccessToken();
        token.setId(IdUtil.getSnowflakeNextId());
        token.setScope("PO");
        token.setTokenHash(DigestUtil.sha256Hex(rawToken));
        token.setPoId(poId);
        token.setSupplierId(supplierId);
        token.setExpiresAt(LocalDateTime.now().plusHours(poConfirmHours));
        accessTokenMapper.save(token);
        stringRedisTemplate.opsForValue().set(PO_CACHE_PREFIX + poId + ":" + supplierId, rawToken,
                Duration.ofHours(poConfirmHours));
        return rawToken;
    }

    @Override
    public String poUrl(String rawToken) {
        return publicBaseUrl + "/po/" + rawToken;
    }

    @Override
    public AccessToken validatePoToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("订单链接无效");
        }
        AccessToken token = accessTokenMapper.loadByHash(DigestUtil.sha256Hex(rawToken.trim()));
        if (token == null || !"PO".equals(token.getScope())) {
            throw new IllegalArgumentException("订单链接无效或已被替换");
        }
        if (token.getRevokedAt() != null) {
            throw new IllegalArgumentException("订单链接已失效，请联系采购员");
        }
        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("订单链接已过期，请联系采购员重新发送");
        }
        return token;
    }

    @Override
    public void revokeByPo(Long poId) {
        accessTokenMapper.revokeByPo(poId, LocalDateTime.now());
    }
}
