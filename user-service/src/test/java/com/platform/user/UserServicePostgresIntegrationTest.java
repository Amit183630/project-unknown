package com.platform.user;

import com.platform.user.auth.RefreshTokenRepository;
import com.platform.user.user.Role;
import com.platform.user.user.RoleRepository;
import com.platform.user.user.User;
import com.platform.user.user.UserRepository;
import com.platform.user.user.UserStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.PageRequest;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies Flyway migrations + Hibernate schema validation + PostgreSQL repositories.
 * Runs automatically when Docker is available; cleanly skipped otherwise.
 */
@SpringBootTest(properties = {
        "management.opentelemetry.tracing.export.otlp.enabled=false",
        "management.opentelemetry.logging.export.otlp.enabled=false"
})
@Testcontainers(disabledWithoutDocker = true)
class UserServicePostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine")
            .withStartupTimeout(java.time.Duration.ofMinutes(2));

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    void flywayMigrationsSeedRolesAndPersistUuidV7Users() {
        Role userRole = roleRepository.findByName("USER").orElseThrow();
        assertThat(roleRepository.findByName("ADMIN")).isPresent();

        User user = new User("pg-test@example.com", "PG User", "$argon2id$test", false);
        user.markEmailVerified();
        user.setRoles(Set.of(userRole));
        User saved = userRepository.saveAndFlush(user);

        assertThat(saved.getId().version()).isEqualTo(7);
        assertThat(userRepository.findActiveByEmail("PG-TEST@EXAMPLE.COM")).isPresent();
        assertThat(userRepository.findAllActive(PageRequest.of(0, 10)).getTotalElements()).isGreaterThanOrEqualTo(1);
        assertThat(userRepository.findAllActiveByStatus(UserStatus.ACTIVE, PageRequest.of(0, 10)).getTotalElements()).isGreaterThanOrEqualTo(1);
        assertThat(userRepository.searchActive("pg-test", PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
        assertThat(userRepository.searchActiveByStatus("pg-test", UserStatus.ACTIVE, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
        assertThat(refreshTokenRepository.count()).isZero();
    }
}
