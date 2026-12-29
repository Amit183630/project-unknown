package com.platform.user.notification;

import com.platform.user.otp.OtpChannel;
import com.platform.user.otp.OtpPurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Zero-config local development adapter for WhatsApp & SMS OTPs.
 * Logs the generated OTP code so you can test end-to-end without paid provider credentials.
 * Switch to real delivery with: app.messaging.provider=twilio
 */
@Service
@ConditionalOnProperty(name = "app.messaging.provider", havingValue = "log", matchIfMissing = true)
public class LoggingPhoneOtpSender implements PhoneOtpSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingPhoneOtpSender.class);

    @Override
    @Async
    public void sendOtp(String phoneNumberE164, String otpCode, OtpChannel channel, OtpPurpose purpose, Duration ttl) {
        log.info("[DEV {} OTP] to={} purpose={} code={} expiresIn={}m "
                + "(set MESSAGING_PROVIDER=twilio with Twilio creds for real delivery)",
                channel, phoneNumberE164, purpose, otpCode, Math.max(1, ttl.toMinutes()));
    }
}
