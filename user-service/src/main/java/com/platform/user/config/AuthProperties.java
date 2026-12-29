package com.platform.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(
        int maxFailedLoginAttempts,
        Duration lockoutDuration,
        boolean defaultMfaEnabled
) {
}
