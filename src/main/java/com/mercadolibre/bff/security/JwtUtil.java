package com.mercadolibre.bff.security;

import com.mercadolibre.bff.shared.exception.ExpiredJwtException;
import com.mercadolibre.bff.shared.exception.InvalidJwtException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Validates incoming JWTs and extracts claims.
 * This service does NOT generate tokens — the BFF only validates externally issued JWTs.
 */
@Component
public class JwtUtil {

    private final SecretKey secretKey;

    public JwtUtil(@Value("${jwt.secret}") final String secret) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Validates the JWT signature and expiry, then returns the parsed Claims.
     *
     * @throws ExpiredJwtException if the token's exp claim is in the past
     * @throws InvalidJwtException for bad signature, malformed token, or missing id claim
     */
    public Claims validateAndExtract(final String token) {
        try {
            final Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            validateRequiredClaims(claims);
            return claims;

        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            throw new ExpiredJwtException();
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidJwtException("Invalid JWT token: " + e.getMessage());
        }
    }

    private void validateRequiredClaims(final Claims claims) {
        if (claims.get("id") == null) {
            throw new InvalidJwtException("JWT missing required claim: id");
        }
    }
}
