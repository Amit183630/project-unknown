package com.platform.user.auth.dto;

import com.platform.user.otp.OtpChannel;

public record OtpChallengeResponse(
        boolean otpRequired,
        String challengeId,
        long expiresInSeconds,
        OtpChannel channel,
        String maskedDestination,
        String message
) {
}
