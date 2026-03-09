package com.mercadolibre.bff.security;

import com.mercadolibre.bff.shared.exception.ExpiredJwtException;
import com.mercadolibre.bff.shared.exception.InvalidJwtException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtUtilTest {

    private static final String SECRET = "test-secret-key-for-unit-tests-only-256bits!!";
    private JwtUtil jwtUtil;
    private SecretKey secretKey;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil(SECRET);
        secretKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    private String buildToken(final String id, final String role, final Date expiry) {
        return Jwts.builder()
                .claim("id", id)
                .claim("role", role)
                .expiration(expiry)
                .signWith(secretKey)
                .compact();
    }

    @Test
    void validToken_extractsIdAndRole() {
        final String token = buildToken("user-123", "BUYER",
                new Date(System.currentTimeMillis() + 60_000));

        final Claims claims = jwtUtil.validateAndExtract(token);

        assertThat(claims.get("id", String.class)).isEqualTo("user-123");
        assertThat(claims.get("role", String.class)).isEqualTo("BUYER");
    }

    @Test
    void expiredToken_throwsExpiredJwtException() {
        final String token = buildToken("user-123", "BUYER",
                new Date(System.currentTimeMillis() - 1_000));

        assertThatThrownBy(() -> jwtUtil.validateAndExtract(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tamperedToken_throwsInvalidJwtException() {
        final String token = buildToken("user-123", "BUYER",
                new Date(System.currentTimeMillis() + 60_000));
        // Corrupt the signature by appending garbage
        final String tampered = token + "tampered";

        assertThatThrownBy(() -> jwtUtil.validateAndExtract(tampered))
                .isInstanceOf(InvalidJwtException.class);
    }

    @Test
    void tokenSignedWithDifferentKey_throwsInvalidJwtException() {
        final SecretKey wrongKey = Keys.hmacShaKeyFor(
                "wrong-secret-key-that-is-also-256bits-long!!".getBytes(StandardCharsets.UTF_8));
        final String token = Jwts.builder()
                .claim("id", "user-123")
                .claim("role", "BUYER")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(wrongKey)
                .compact();

        assertThatThrownBy(() -> jwtUtil.validateAndExtract(token))
                .isInstanceOf(InvalidJwtException.class);
    }

    @Test
    void tokenMissingIdClaim_throwsInvalidJwtException() {
        final String token = Jwts.builder()
                .claim("role", "BUYER")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(secretKey)
                .compact();

        assertThatThrownBy(() -> jwtUtil.validateAndExtract(token))
                .isInstanceOf(InvalidJwtException.class)
                .hasMessageContaining("id");
    }

    @Test
    void sellerRole_extractedCorrectly() {
        final String token = buildToken("seller-456", "SELLER",
                new Date(System.currentTimeMillis() + 60_000));

        final Claims claims = jwtUtil.validateAndExtract(token);

        assertThat(claims.get("id", String.class)).isEqualTo("seller-456");
        assertThat(claims.get("role", String.class)).isEqualTo("SELLER");
    }
}
