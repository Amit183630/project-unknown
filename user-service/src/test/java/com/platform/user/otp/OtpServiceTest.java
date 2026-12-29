package com.platform.user.otp;

import com.platform.user.config.OtpProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OtpServiceTest {

    private StringRedisTemplate redis;
    private ValueOperations<String, String> valueOps;
    private OtpService otpService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);

        OtpProperties props = new OtpProperties(
                6,
                Duration.ofMinutes(10),
                Duration.ofMinutes(5),
                Duration.ofMinutes(10),
                3,
                Duration.ofSeconds(60),
                "test-pepper-secret-value-at-least-32-chars"
        );
        otpService = new OtpService(redis, props);
    }

    @Test
    void issueStoresHashedOtpNeverPlaintextAndVerifiesSuccessfully() {
        OtpService.IssuedOtp issued = otpService.issue(OtpPurpose.EMAIL_VERIFICATION, "Alice@Example.com", false);
        assertThat(issued.code()).matches("\\d{6}");

        ArgumentCaptor<String> storedHashCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOps).set(eq("otp:EMAIL_VERIFICATION:alice@example.com"), storedHashCaptor.capture(), eq(Duration.ofMinutes(10)));
        String storedHash = storedHashCaptor.getValue();
        assertThat(storedHash).doesNotContain(issued.code()).hasSize(64);

        when(valueOps.get("otp:EMAIL_VERIFICATION:alice@example.com")).thenReturn(storedHash);
        OtpVerificationResult result = otpService.verify(OtpPurpose.EMAIL_VERIFICATION, "alice@example.com", issued.code());
        assertThat(result).isInstanceOf(OtpVerificationResult.Verified.class);
        verify(redis).delete("otp:EMAIL_VERIFICATION:alice@example.com");
    }

    @Test
    void verifyReturnsExpiredWhenKeyMissing() {
        when(valueOps.get("otp:EMAIL_VERIFICATION:alice@example.com")).thenReturn(null);
        assertThat(otpService.verify(OtpPurpose.EMAIL_VERIFICATION, "alice@example.com", "123456"))
                .isInstanceOf(OtpVerificationResult.Expired.class);
    }

    @Test
    void verifyTracksAttemptsAndInvalidatesOnMaxAttempts() {
        when(valueOps.get("otp:EMAIL_VERIFICATION:alice@example.com"))
                .thenReturn("0".repeat(64));
        when(valueOps.increment("otp:attempts:EMAIL_VERIFICATION:alice@example.com"))
                .thenReturn(1L, 3L);

        OtpVerificationResult first = otpService.verify(OtpPurpose.EMAIL_VERIFICATION, "alice@example.com", "000000");
        assertThat(first).isEqualTo(new OtpVerificationResult.Invalid(2));

        OtpVerificationResult third = otpService.verify(OtpPurpose.EMAIL_VERIFICATION, "alice@example.com", "000000");
        assertThat(third).isInstanceOf(OtpVerificationResult.TooManyAttempts.class);
        verify(redis).delete("otp:EMAIL_VERIFICATION:alice@example.com");
    }

    @Test
    void issueThrowsWhenCooldownActive() {
        when(redis.hasKey("otp:cooldown:PASSWORD_RESET:alice@example.com")).thenReturn(true);
        assertThatThrownBy(() -> otpService.issue(OtpPurpose.PASSWORD_RESET, "alice@example.com", true))
                .isInstanceOf(OtpService.CooldownActiveException.class);
    }

    @Test
    void issueSetsCooldownKey() {
        otpService.issue(OtpPurpose.LOGIN_MFA, "challenge-1", false);
        verify(valueOps).set(eq("otp:cooldown:LOGIN_MFA:challenge-1"), eq("1"), any(Duration.class));
    }
}
