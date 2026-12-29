package com.platform.user.notification;

import com.platform.user.otp.OtpPurpose;

import java.time.Duration;

/**
 * Port interface for outbound email delivery. Swap SmtpEmailSender for SES/SendGrid/Resend
 * in future products without touching auth or user logic.
 */
public interface EmailSender {

    void sendOtpEmail(String toEmail, String displayName, String otpCode, OtpPurpose purpose, Duration ttl);
}
