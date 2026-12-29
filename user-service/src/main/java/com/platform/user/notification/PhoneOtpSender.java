package com.platform.user.notification;

import com.platform.user.otp.OtpChannel;
import com.platform.user.otp.OtpPurpose;

import java.time.Duration;

/**
 * Port interface for outbound phone OTP delivery (WhatsApp or SMS).
 * Local dev uses LoggingPhoneOtpSender; production uses TwilioPhoneOtpSender
 * (or swap in Meta WhatsApp Cloud API / AWS SNS later without touching auth logic).
 */
public interface PhoneOtpSender {

    void sendOtp(String phoneNumberE164, String otpCode, OtpChannel channel, OtpPurpose purpose, Duration ttl);
}
