package com.theater.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * JWT 工具类
 * <p>
 * 为什么用 JWT 而不用 Session：
 * 服务端无状态，天然支持多实例部署，横向扩容不用做 session 共享。
 * <p>
 * 注意 JWT 的局限（面试常问）：签发后无法主动作废，payload 只是 Base64 不是加密。
 * 所以 token 里只放 userId、username，绝不放密码等敏感信息。
 */
@Slf4j
@Component
public class JwtUtil {

    @Value("${theater.jwt.secret}")
    private String secret;

    @Value("${theater.jwt.expire-seconds}")
    private Long expireSeconds;

    private static final String CLAIM_USER_ID = "uid";
    private static final String CLAIM_USERNAME = "uname";

    /** 生成 token */
    public String generateToken(Long userId, String username) {
        Date now = new Date();
        Date expireAt = new Date(now.getTime() + expireSeconds * 1000);
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .claim(CLAIM_USER_ID, userId)
                .claim(CLAIM_USERNAME, username)
                .setIssuedAt(now)
                .setExpiration(expireAt)
                .signWith(SignatureAlgorithm.HS256, secret)
                .compact();
    }

    /**
     * 解析 token
     *
     * @return 解析成功返回 Claims；token 无效或过期返回 null
     */
    public Claims parseToken(String token) {
        try {
            return Jwts.parser()
                    .setSigningKey(secret)
                    .parseClaimsJws(token)
                    .getBody();
        } catch (ExpiredJwtException e) {
            log.debug("token 已过期");
            return null;
        } catch (Exception e) {
            log.debug("token 解析失败: {}", e.getMessage());
            return null;
        }
    }

    public Long getUserId(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            return null;
        }
        Object uid = claims.get(CLAIM_USER_ID);
        return uid == null ? null : Long.valueOf(uid.toString());
    }

    /** token 剩余有效秒数，前端可据此提前续期 */
    public long getExpireSeconds() {
        return expireSeconds;
    }
}
