package com.platform.gateway.filter;

import com.platform.gateway.context.RequestContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String incoming = request.getHeader(CORRELATION_ID_HEADER);
        String correlationId = (incoming != null && !incoming.isBlank())
                ? incoming.trim()
                : generateUuidV7().toString();

        response.setHeader(CORRELATION_ID_HEADER, correlationId);
        RequestContext.RequestMetadata metadata = new RequestContext.RequestMetadata(
                correlationId,
                extractClientIp(request)
        );

        try {
            MDC.put(MDC_KEY, correlationId);
            ScopedValue.where(RequestContext.CURRENT, metadata).run(() -> {
                try {
                    filterChain.doFilter(request, response);
                } catch (IOException | ServletException ex) {
                    throw new UncheckedServletException(ex);
                }
            });
        } catch (UncheckedServletException ex) {
            if (ex.getCause() instanceof IOException ioe) {
                throw ioe;
            }
            if (ex.getCause() instanceof ServletException se) {
                throw se;
            }
            throw ex;
        } finally {
            MDC.remove(MDC_KEY);
        }
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private UUID generateUuidV7() {
        long timestampMs = Instant.now().toEpochMilli();
        byte[] randomBytes = new byte[10];
        RANDOM.nextBytes(randomBytes);
        long msb = (timestampMs << 16) | 0x7000L
                | ((randomBytes[0] & 0x0FL) << 8)
                | (randomBytes[1] & 0xFFL);
        long lsb = 0;
        for (int i = 2; i < 10; i++) {
            lsb = (lsb << 8) | (randomBytes[i] & 0xFFL);
        }
        lsb = (lsb & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L;
        return new UUID(msb, lsb);
    }

    private static final class UncheckedServletException extends RuntimeException {
        UncheckedServletException(Exception cause) {
            super(cause);
        }
    }
}
