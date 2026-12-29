package com.platform.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app.gateway")
public record GatewayProperties(
        Services services,
        Timeouts timeouts,
        RateLimit rateLimit,
        Cors cors
) {
    public record Services(String userServiceUrl) {
    }

    public record Timeouts(Duration connect, Duration read) {
    }

    public record RateLimit(
            long authCapacity,
            Duration authPeriod,
            long apiCapacity,
            Duration apiPeriod,
            boolean failOpen
    ) {
    }

    public record Cors(List<String> allowedOrigins) {
    }
}
