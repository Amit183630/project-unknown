package com.platform.user.auth;

import com.platform.user.common.id.UuidV7Generator;
import com.platform.user.common.web.ApiException;
import com.platform.user.config.JwtProperties;
import com.platform.user.user.User;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Manages opaque CSPRNG refresh tokens:
 * - Stored only as SHA-256 hex digest in PostgreSQL
 * - Single-use rotation on every refresh
 * - Reuse detection: presenting a revoked token revokes its entire family
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final JwtProperties props;

    public RefreshTokenService(RefreshTokenRepository repository, JwtProperties props) {
        this.repository = repository;
        this.props = props;
    }

    public record IssuedRefreshToken(String rawToken, UUID tokenId, UUID familyId, Instant expiresAt) {
    }

    public record RotationResult(User user, IssuedRefreshToken newToken) {
    }

    @Transactional
    public IssuedRefreshToken issue(User user, @Nullable UUID familyId, @Nullable String userAgent, @Nullable String ipAddress) {
        String raw = generateOpaqueToken();
        String hash = sha256(raw);
        Instant expiresAt = Instant.now().plus(props.refreshTokenTtl());
        UUID effectiveFamily = familyId != null ? familyId : UuidV7Generator.generate();

        RefreshToken entity = new RefreshToken(user, effectiveFamily, hash, userAgent, ipAddress, expiresAt);
        repository.save(entity);
        return new IssuedRefreshToken(raw, entity.getId(), effectiveFamily, expiresAt);
    }

    @Transactional
    public RotationResult rotate(String rawToken, @Nullable String userAgent, @Nullable String ipAddress) {
        Instant now = Instant.now();
        String hash = sha256(rawToken);
        RefreshToken existing = repository.findByTokenHash(hash)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh token is invalid"));

        if (existing.isRevoked()) {
            // Token reuse detected — compromise signal! Revoke the whole session family.
            log.warn("Refresh token reuse detected for user={} family={}. Revoking family.",
                    existing.getUser().getId(), existing.getFamilyId());
            repository.revokeFamily(existing.getFamilyId(), now);
            throw ApiException.unauthorized("REFRESH_TOKEN_REUSED", "Refresh token has already been used. Please sign in again.");
        }

        if (existing.isExpired(now)) {
            existing.revoke(now, null);
            throw ApiException.unauthorized("REFRESH_TOKEN_EXPIRED", "Refresh token has expired");
        }

        User user = existing.getUser();
        IssuedRefreshToken next = issue(user, existing.getFamilyId(), userAgent, ipAddress);
        existing.revoke(now, next.tokenId());
        return new RotationResult(user, next);
    }

    @Transactional
    public void revokeByRawToken(String rawToken) {
        repository.findByTokenHash(sha256(rawToken)).ifPresent(token ->
                repository.revokeFamily(token.getFamilyId(), Instant.now()));
    }

    @Transactional
    public void revokeAllForUser(UUID userId) {
        repository.revokeAllForUser(userId, Instant.now());
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[48];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
