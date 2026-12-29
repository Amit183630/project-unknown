package com.platform.user.otp;

import com.platform.user.config.OtpProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Redis-backed OTP lifecycle service:
 * - CSPRNG numeric OTP generation
 * - HMAC-SHA256 hashing with server pepper (never stored plaintext)
 * - Constant-time comparison via MessageDigest.isEqual
 * - Attempt cap & resend cooldown
 */
@Service
public class OtpService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;
    private final OtpProperties props;

    public OtpService(StringRedisTemplate redis, OtpProperties props) {
        this.redis = redis;
        this.props = props;
    }

    public record IssuedOtp(String code, Duration ttl) {
    }

    public IssuedOtp issue(OtpPurpose purpose, String target, boolean enforceCooldown) {
        String normalizedTarget = normalize(target);
        String cooldownKey = cooldownKey(purpose, normalizedTarget);

        if (enforceCooldown && Boolean.TRUE.equals(redis.hasKey(cooldownKey))) {
            throw new CooldownActiveException("Please wait before requesting another verification code.");
        }

        String code = generateNumericCode(props.length());
        Duration ttl = ttlFor(purpose);
        String hash = hash(purpose, normalizedTarget, code);

        redis.opsForValue().set(otpKey(purpose, normalizedTarget), hash, ttl);
        redis.opsForValue().set(attemptsKey(purpose, normalizedTarget), "0", ttl);
        redis.opsForValue().set(cooldownKey, "1", props.resendCooldown());

        return new IssuedOtp(code, ttl);
    }

    public void storeMetadata(OtpPurpose purpose, String target, String metadata, Duration ttl) {
        redis.opsForValue().set(metaKey(purpose, normalize(target)), metadata, ttl);
    }

    public Optional<String> getMetadata(OtpPurpose purpose, String target) {
        return Optional.ofNullable(redis.opsForValue().get(metaKey(purpose, normalize(target))));
    }

    public OtpVerificationResult verify(OtpPurpose purpose, String target, String submittedCode) {
        String normalizedTarget = normalize(target);
        String oKey = otpKey(purpose, normalizedTarget);
        String aKey = attemptsKey(purpose, normalizedTarget);
        String mKey = metaKey(purpose, normalizedTarget);

        String storedHash = redis.opsForValue().get(oKey);
        if (storedHash == null) {
            return new OtpVerificationResult.Expired();
        }

        String expectedHash = hash(purpose, normalizedTarget, submittedCode.trim());
        boolean match = MessageDigest.isEqual(
                storedHash.getBytes(StandardCharsets.UTF_8),
                expectedHash.getBytes(StandardCharsets.UTF_8)
        );

        if (match) {
            redis.delete(oKey);
            redis.delete(aKey);
            redis.delete(mKey);
            return new OtpVerificationResult.Verified();
        }

        Long attempts = redis.opsForValue().increment(aKey);
        int used = attempts == null ? props.maxAttempts() : attempts.intValue();
        int remaining = Math.max(0, props.maxAttempts() - used);

        if (remaining == 0) {
            redis.delete(oKey);
            redis.delete(aKey);
            redis.delete(mKey);
            return new OtpVerificationResult.TooManyAttempts();
        }

        return new OtpVerificationResult.Invalid(remaining);
    }

    public Duration ttlFor(OtpPurpose purpose) {
        return switch (purpose) {
            case EMAIL_VERIFICATION, PHONE_VERIFICATION -> props.verificationTtl();
            case LOGIN_MFA -> props.loginTtl();
            case PASSWORD_RESET -> props.resetTtl();
        };
    }

    private String generateNumericCode(int length) {
        int bound = (int) Math.pow(10, length);
        int value = RANDOM.nextInt(bound);
        return String.format("%0" + length + "d", value);
    }

    private String hash(OtpPurpose purpose, String target, String code) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(props.pepper().getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            String payload = purpose.name() + ":" + target + ":" + code;
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute OTP HMAC", ex);
        }
    }

    private String normalize(String target) {
        return target.trim().toLowerCase();
    }

    private String otpKey(OtpPurpose purpose, String target) {
        return "otp:" + purpose.name() + ":" + target;
    }

    private String attemptsKey(OtpPurpose purpose, String target) {
        return "otp:attempts:" + purpose.name() + ":" + target;
    }

    private String cooldownKey(OtpPurpose purpose, String target) {
        return "otp:cooldown:" + purpose.name() + ":" + target;
    }

    private String metaKey(OtpPurpose purpose, String target) {
        return "otp:meta:" + purpose.name() + ":" + target;
    }

    public static class CooldownActiveException extends RuntimeException {
        public CooldownActiveException(String message) {
            super(message);
        }
    }
}
