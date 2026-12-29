package com.platform.gateway.filter;

import com.platform.gateway.config.GatewayProperties;
import com.platform.gateway.context.RequestContext;
import com.platform.gateway.web.ProblemDetailWriter;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Distributed Redis-backed rate limiter:
 * - Auth endpoints (/api/v1/auth/**): strict per-IP limit (brute-force & OTP abuse protection)
 * - Authenticated API endpoints: per-userId limit (falls back to client IP)
 */
public class GatewayRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(GatewayRateLimitFilter.class);

    private final ProxyManager<String> proxyManager;
    private final GatewayProperties.RateLimit config;
    private final ProblemDetailWriter problemWriter;

    public GatewayRateLimitFilter(
            ProxyManager<String> proxyManager,
            GatewayProperties gatewayProperties,
            ProblemDetailWriter problemWriter
    ) {
        this.proxyManager = proxyManager;
        this.config = gatewayProperties.rateLimit();
        this.problemWriter = problemWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator/")
                || path.startsWith("/fallback/")
                || path.equals("/.well-known/jwks.json");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        boolean isAuthRoute = request.getRequestURI().startsWith("/api/v1/auth/");
        long capacity = isAuthRoute ? config.authCapacity() : config.apiCapacity();
        Duration period = isAuthRoute ? config.authPeriod() : config.apiPeriod();
        String bucketKey = resolveKey(request, isAuthRoute);

        try {
            Bucket bucket = proxyManager.builder().build(bucketKey, () -> BucketConfiguration.builder()
                    .addLimit(Bandwidth.builder()
                            .capacity(capacity)
                            .refillGreedy(capacity, period)
                            .build())
                    .build());

            ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
            response.setHeader("RateLimit-Limit", String.valueOf(capacity));
            response.setHeader("RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));

            if (probe.isConsumed()) {
                filterChain.doFilter(request, response);
                return;
            }

            long retryAfterSeconds = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
            problemWriter.write(
                    response,
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many requests. Please retry after " + retryAfterSeconds + " second(s)."
            );
        } catch (RuntimeException ex) {
            if (config.failOpen()) {
                log.warn("Rate limiter backend unavailable (fail-open enabled); allowing request [key={}]", bucketKey, ex);
                filterChain.doFilter(request, response);
                return;
            }
            problemWriter.write(
                    response,
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "RATE_LIMITER_UNAVAILABLE",
                    "Rate limiting service is temporarily unavailable."
            );
        }
    }

    private String resolveKey(HttpServletRequest request, boolean isAuthRoute) {
        if (isAuthRoute) {
            return "rl:auth:ip:" + clientIp(request);
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof Jwt jwt) {
            return "rl:api:user:" + jwt.getSubject();
        }
        return "rl:api:ip:" + clientIp(request);
    }

    private String clientIp(HttpServletRequest request) {
        String ip = RequestContext.clientIp();
        return (ip != null && !ip.isBlank()) ? ip : request.getRemoteAddr();
    }
}
