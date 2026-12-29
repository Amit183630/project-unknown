package com.platform.user.auth.dto;

import com.platform.user.otp.OtpChannel;
import com.platform.user.otp.OtpPurpose;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

public record ResendOtpRequest(
        @NotBlank @Email String email,
        @NotNull OtpPurpose purpose,
        @Nullable OtpChannel channel
) {
}
