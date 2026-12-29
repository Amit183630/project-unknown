package com.platform.user.auth;

import com.platform.user.common.web.ApiException;
import com.platform.user.config.JwtProperties;
import com.platform.user.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RefreshTokenServiceTest {

    private RefreshTokenRepository repository;
    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        repository = mock(RefreshTokenRepository.class);
        JwtProperties props = new JwtProperties(
                "https://auth.platform.test",
                Duration.ofMinutes(15),
                Duration.ofDays(14),
                "", "", "kid-1"
        );
        service = new RefreshTokenService(repository, props);
    }

    @Test
    void issueStoresSha256HashNeverRawToken() {
        User user = new User("alice@example.com", "Alice", "hash", false);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RefreshTokenService.IssuedRefreshToken issued = service.issue(user, null, "JUnit", "127.0.0.1");

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getTokenHash())
                .hasSize(64)
                .isNotEqualTo(issued.rawToken());
    }

    @Test
    void presentingRevokedTokenRevokesEntireFamily() {
        User user = new User("alice@example.com", "Alice", "hash", false);
        UUID familyId = UUID.randomUUID();
        RefreshToken alreadyRevoked = new RefreshToken(user, familyId, "h", "JUnit", "127.0.0.1", Instant.now().plusSeconds(3600));
        alreadyRevoked.revoke(Instant.now().minusSeconds(60), UUID.randomUUID());

        when(repository.findByTokenHash(any())).thenReturn(Optional.of(alreadyRevoked));

        assertThatThrownBy(() -> service.rotate("some-old-token", "JUnit", "127.0.0.1"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).code())
                .isEqualTo("REFRESH_TOKEN_REUSED");

        verify(repository).revokeFamily(eq(familyId), any(Instant.class));
    }
}
