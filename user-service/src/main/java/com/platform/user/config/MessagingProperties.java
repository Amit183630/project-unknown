package com.platform.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.messaging")
public record MessagingProperties(
        String provider,
        String appName,
        Twilio twilio
) {
    public record Twilio(
            String accountSid,
            String authToken,
            String smsFrom,
            String whatsappFrom,
            String whatsappContentSid
    ) {
    }
}
