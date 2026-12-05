package com.sugarjar.security;

import com.sugarjar.config.SugarJarProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

/**
 * 签发与校验 JWT。
 * accessToken：短期（默认 2 小时），每个请求放在 Authorization: Bearer 里；
 * refreshToken：长期（默认 30 天），只用来换新的 accessToken，jti 记在 Redis 里以便登出和轮换。
 */
@Service
public class JwtService {

    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";
    private static final String ISSUER = "sugarjar";

    private final SecretKey key;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public JwtService(SugarJarProperties props) {
        String secret = props.getJwt().getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("sugarjar.jwt.secret 至少需要 32 个字符（生产环境用环境变量 JWT_SECRET 设置）");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtl = props.getJwt().getAccessTtl();
        this.refreshTtl = props.getJwt().getRefreshTtl();
    }

    public String createAccessToken(Long userId, String role) {
        return build(userId, role, TYPE_ACCESS, UUID.randomUUID().toString(), accessTtl);
    }

    /** @param jti 调用方生成并存入 Redis 的唯一标识 */
    public String createRefreshToken(Long userId, String jti) {
        return build(userId, null, TYPE_REFRESH, jti, refreshTtl);
    }

    public Duration accessTtl() {
        return accessTtl;
    }

    public Duration refreshTtl() {
        return refreshTtl;
    }

    /** 校验签名、有效期和类型，失败返回 empty。 */
    public Optional<Claims> parse(String token, String expectedType) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).requireIssuer(ISSUER).build()
                    .parseSignedClaims(token).getPayload();
            if (!expectedType.equals(claims.get("typ", String.class))) {
                return Optional.empty();
            }
            return Optional.of(claims);
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private String build(Long userId, String role, String type, String jti, Duration ttl) {
        Instant now = Instant.now();
        JwtBuilder builder = Jwts.builder()
                .issuer(ISSUER)
                .subject(String.valueOf(userId))
                .id(jti)
                .claim("typ", type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)));
        if (role != null) {
            builder.claim("role", role);
        }
        return builder.signWith(key).compact();
    }
}
