package com.platform.user.auth;

import com.platform.user.auth.dto.AuthTokensResponse;
import com.platform.user.otp.OtpChannel;

public sealed interface LoginOutcome permits LoginOutcome.TokensIssued, LoginOutcome.OtpChallengeRequired {

    record TokensIssued(AuthTokensResponse tokens) implements LoginOutcome {
    }

    record OtpChallengeRequired(
            String challengeId,
            long expiresInSeconds,
            OtpChannel channel,
            String maskedDestination
    ) implements LoginOutcome {
    }
}
