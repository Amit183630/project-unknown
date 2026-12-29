package com.platform.gateway.filter;

import com.platform.gateway.config.GatewayProperties;
import com.platform.gateway.web.ProblemDetailWriter;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.BucketProxy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.distributed.proxy.RemoteBucketBuilder;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GatewayRateLimitFilterTest {

    @Test
    @SuppressWarnings("unchecked")
    void returns429ProblemDetailWithRetryAfterWhenQuotaExceeded() throws Exception {
        ProxyManager<String> manager = mock(ProxyManager.class);
        RemoteBucketBuilder<String> builder = mock(RemoteBucketBuilder.class);
        BucketProxy bucket = mock(BucketProxy.class);
        when(manager.builder()).thenReturn(builder);
        when(builder.build(anyString(), any(Supplier.class))).thenReturn(bucket);
        when(bucket.tryConsumeAndReturnRemaining(1)).thenReturn(
                ConsumptionProbe.rejected(0, Duration.ofSeconds(12).toNanos(), 0)
        );

        GatewayProperties props = new GatewayProperties(
                new GatewayProperties.Services("http://localhost:8081"),
                new GatewayProperties.Timeouts(Duration.ofSeconds(3), Duration.ofSeconds(10)),
                new GatewayProperties.RateLimit(10, Duration.ofMinutes(1), 100, Duration.ofMinutes(1), true),
                new GatewayProperties.Cors(List.of("http://localhost:3000"))
        );

        GatewayRateLimitFilter filter = new GatewayRateLimitFilter(manager, props, new ProblemDetailWriter(JsonMapper.builder().build()));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRemoteAddr("203.0.113.10");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(any(), any());
        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getContentType()).contains("problem+json");
        assertThat(response.getHeader("RateLimit-Limit")).isEqualTo("10");
        assertThat(response.getHeader("RateLimit-Remaining")).isEqualTo("0");
        assertThat(response.getHeader("Retry-After")).isEqualTo("12");
        assertThat(response.getContentAsString()).contains("RATE_LIMIT_EXCEEDED");
    }
}
