package com.platform.user.common.web;

import com.platform.user.common.context.RequestContext;
import com.platform.user.common.id.UuidV7Generator;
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

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String incoming = request.getHeader(CORRELATION_ID_HEADER);
        String correlationId = (incoming != null && !incoming.isBlank())
                ? incoming.trim()
                : UuidV7Generator.generate().toString();

        response.setHeader(CORRELATION_ID_HEADER, correlationId);
        RequestContext.RequestMetadata metadata = new RequestContext.RequestMetadata(
                correlationId,
                extractClientIp(request),
                request.getHeader("User-Agent")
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

    private static final class UncheckedServletException extends RuntimeException {
        UncheckedServletException(Exception cause) {
            super(cause);
        }
    }
}
