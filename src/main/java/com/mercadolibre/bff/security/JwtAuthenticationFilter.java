package com.mercadolibre.bff.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mercadolibre.bff.shared.exception.ExpiredJwtException;
import com.mercadolibre.bff.shared.exception.InvalidJwtException;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Reads the Authorization: Bearer header, validates the JWT, and populates the SecurityContext.
 * JWT errors (expired, invalid) are handled here — they never reach GlobalExceptionHandler.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String HEADER_NAME = "Authorization";

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(final JwtUtil jwtUtil, final ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request,
                                    final HttpServletResponse response,
                                    final FilterChain filterChain)
            throws ServletException, IOException {

        final String header = request.getHeader(HEADER_NAME);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        final String token = header.substring(BEARER_PREFIX.length());
        try {
            final Claims claims = jwtUtil.validateAndExtract(token);
            final String id = claims.get("id", String.class);
            final String role = claims.get("role", String.class);
            final String authority = "ROLE_" + (role != null ? role.toUpperCase() : "USER");

            final UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(
                            id,
                            null,
                            List.of(new SimpleGrantedAuthority(authority))
                    );
            SecurityContextHolder.getContext().setAuthentication(auth);
            filterChain.doFilter(request, response);

        } catch (ExpiredJwtException e) {
            writeErrorResponse(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED",
                    "JWT token has expired", request.getRequestURI());
        } catch (InvalidJwtException e) {
            writeErrorResponse(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED",
                    e.getMessage(), request.getRequestURI());
        }
    }

    private void writeErrorResponse(final HttpServletResponse response,
                                    final int status,
                                    final String error,
                                    final String message,
                                    final String path) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        final Map<String, Object> body = Map.of(
                "timestamp", Instant.now().toString(),
                "status", status,
                "error", error,
                "message", message,
                "path", path
        );
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
