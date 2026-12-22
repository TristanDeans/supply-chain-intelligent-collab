package org.td.auth.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 签发与解析（HS256）。
 */
@Component
public class JwtUtil {

    @Value("${td.jwt.secret}")
    private String secret;

    @Value("${td.jwt.expire-minutes:120}")
    private long expireMinutes;

    private SecretKey key;

    @PostConstruct
    public void init() {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("td.jwt.secret 至少需要 32 字节，当前 " + bytes.length + " 字节");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    /**
     * 签发 token：sub=userId，附带 tenantId/userType/username/jti。
     */
    public String issue(Long userId, Long tenantId, Integer userType, String username, Long pwdv) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + expireMinutes * 60_000L);
        JwtBuilder builder = Jwts.builder()
                .setSubject(String.valueOf(userId))
                .claim("tenantId", tenantId)
                .claim("userType", userType)
                .claim("username", username)
                .setId(UUID.randomUUID().toString())
                .setIssuedAt(now)
                .setExpiration(expiration);
        if (pwdv != null) {
            builder.claim("pwdv", pwdv);
        }
        return builder.signWith(key, SignatureAlgorithm.HS256).compact();
    }

    /**
     * 解析 token；非法或过期抛 io.jsonwebtoken.JwtException。
     */
    public Claims parse(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public long getExpireSeconds() {
        return expireMinutes * 60;
    }
}
