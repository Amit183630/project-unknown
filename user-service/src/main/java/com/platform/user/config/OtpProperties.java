package com.platform.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.otp")
public record OtpProperties(
        int length,
        Duration verificationTtl,
        Duration loginTtl,
        Duration resetTtl,
        int maxAttempts,
        Duration resendCooldown,
        String pepper
) {
}
