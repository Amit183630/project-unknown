package com.platform.user.user.dto;

import com.platform.user.otp.OtpChannel;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record UpdateProfileRequest(
        @Nullable @Size(min = 2, max = 120) String displayName,
        @Nullable @Pattern(regexp = "^$|\\+[1-9]\\d{6,14}$", message = "Phone must be in E.164 format, e.g. +919876543210") String phoneNumber,
        @Nullable OtpChannel preferredOtpChannel,
        @Nullable Boolean mfaEnabled
) {
}
