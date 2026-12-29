package com.platform.gateway.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class IdentityPropagationFilterTest {

    private final IdentityPropagationFilter filter = new IdentityPropagationFilter();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void stripsSpoofedIdentityHeadersForUnauthenticatedRequests() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/auth/login");
        request.addHeader("X-User-Id", "attacker-id");
        request.addHeader("X-User-Roles", "ADMIN");
        request.addHeader("X-Gateway-Verified", "true");
        MockHttpServletResponse response = new MockHttpServletResponse();

        AtomicReference<HttpServletRequest> seen = new AtomicReference<>();
        FilterChain chain = (req, res) -> seen.set((HttpServletRequest) req);

        filter.doFilter(request, response, chain);

        assertThat(seen.get().getHeader("X-User-Id")).isNull();
        assertThat(seen.get().getHeader("X-User-Roles")).isNull();
        assertThat(seen.get().getHeader("X-Gateway-Verified")).isNull();
    }

    @Test
    void overwritesSpoofedHeadersWithVerifiedJwtClaims() throws Exception {
        Jwt jwt = Jwt.withTokenValue("tok")
                .header("alg", "RS256")
                .subject("user-123")
                .claim("email", "alice@example.com")
                .claim("roles", List.of("USER"))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/users/me");
        request.addHeader("X-User-Id", "spoofed-admin");
        request.addHeader("X-User-Roles", "ADMIN");
        MockHttpServletResponse response = new MockHttpServletResponse();

        AtomicReference<HttpServletRequest> seen = new AtomicReference<>();
        FilterChain chain = (req, res) -> seen.set((HttpServletRequest) req);

        filter.doFilter(request, response, chain);

        assertThat(seen.get().getHeader("X-User-Id")).isEqualTo("user-123");
        assertThat(seen.get().getHeader("X-User-Email")).isEqualTo("alice@example.com");
        assertThat(seen.get().getHeader("X-User-Roles")).isEqualTo("USER");
        assertThat(seen.get().getHeader("X-Gateway-Verified")).isEqualTo("true");
    }
}
