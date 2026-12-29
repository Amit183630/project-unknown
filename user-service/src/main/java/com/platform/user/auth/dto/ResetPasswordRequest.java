package com.platform.user.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank @Email String email,
        @NotBlank @Pattern(regexp = "\\d{4,8}", message = "OTP must be numeric") String otp,
        @NotBlank @Size(min = 8, max = 128) String newPassword
) {
}
