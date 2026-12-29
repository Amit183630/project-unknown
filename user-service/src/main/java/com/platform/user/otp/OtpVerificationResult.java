package com.platform.user.otp;

/**
 * Exhaustive OTP verification outcome for pattern-matching switch handling.
 */
public sealed interface OtpVerificationResult permits
        OtpVerificationResult.Verified,
        OtpVerificationResult.Invalid,
        OtpVerificationResult.Expired,
        OtpVerificationResult.TooManyAttempts {

    record Verified() implements OtpVerificationResult {
    }

    record Invalid(int remainingAttempts) implements OtpVerificationResult {
    }

    record Expired() implements OtpVerificationResult {
    }

    record TooManyAttempts() implements OtpVerificationResult {
    }
}
