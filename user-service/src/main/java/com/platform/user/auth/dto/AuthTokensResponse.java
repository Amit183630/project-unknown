package com.platform.user.auth.dto;

import com.platform.user.user.dto.UserResponse;

import java.time.Instant;

public record AuthTokensResponse(
        String tokenType,
        String accessToken,
        long expiresInSeconds,
        Instant expiresAt,
        String refreshToken,
        Instant refreshExpiresAt,
        UserResponse user
) {
    public static AuthTokensResponse bearer(
            String accessToken,
            long expiresInSeconds,
            Instant expiresAt,
            String refreshToken,
            Instant refreshExpiresAt,
            UserResponse user
    ) {
        return new AuthTokensResponse("Bearer", accessToken, expiresInSeconds, expiresAt, refreshToken, refreshExpiresAt, user);
    }
}
