package com.platform.user.auth.dto;

import com.platform.user.otp.OtpChannel;
import org.jspecify.annotations.Nullable;

public record SendPhoneOtpRequest(
        @Nullable OtpChannel channel
) {
}
