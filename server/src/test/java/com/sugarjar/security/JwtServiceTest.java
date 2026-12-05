package com.sugarjar.security;

import com.sugarjar.config.SugarJarProperties;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;


import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private final JwtService jwt = new JwtService(props());

    private static SugarJarProperties props() {
        SugarJarProperties p = new SugarJarProperties();
        p.getJwt().setSecret("test-secret-test-secret-test-secret-123");
        return p;
    }

    @Test
    void accessTokenRoundTrip() {
        String token = jwt.createAccessToken(42L, "USER");
        Claims claims = jwt.parse(token, JwtService.TYPE_ACCESS).orElseThrow(IllegalStateException::new);
        assertThat(claims.getSubject()).isEqualTo("42");
        assertThat(claims.get("role", String.class)).isEqualTo("USER");
    }

    @Test
    void refreshTokenCannotBeUsedAsAccessToken() {
        String refresh = jwt.createRefreshToken(42L, "jti-1");
        assertThat(jwt.parse(refresh, JwtService.TYPE_ACCESS)).isEmpty();
        assertThat(jwt.parse(refresh, JwtService.TYPE_REFRESH)).isPresent();
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwt.createAccessToken(1L, "ADMIN");
        assertThat(jwt.parse(token + "x", JwtService.TYPE_ACCESS)).isEmpty();
    }
}
