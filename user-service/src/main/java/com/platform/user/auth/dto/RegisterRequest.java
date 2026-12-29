package com.platform.user.auth.dto;

import com.platform.user.otp.OtpChannel;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(min = 2, max = 120) String displayName,
        @NotBlank @Size(min = 8, max = 128) String password,
        @Nullable @Pattern(regexp = "^$|\\+[1-9]\\d{6,14}$", message = "Phone must be in E.164 format, e.g. +919876543210") String phoneNumber,
        @Nullable OtpChannel verificationChannel
) {
}
