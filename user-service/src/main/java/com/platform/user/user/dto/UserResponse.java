package com.platform.user.user.dto;

import com.platform.user.otp.OtpChannel;
import com.platform.user.user.UserStatus;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String displayName,
        @Nullable String phoneNumber,
        boolean phoneVerified,
        OtpChannel preferredOtpChannel,
        UserStatus status,
        boolean emailVerified,
        boolean mfaEnabled,
        Set<String> roles,
        Instant createdAt,
        Instant updatedAt,
        long version
) {
}
