package com.platform.user.config;

import com.platform.user.user.Role;
import com.platform.user.user.RoleRepository;
import com.platform.user.user.User;
import com.platform.user.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * Seeds an initial ADMIN account when APP_BOOTSTRAP_ADMIN_EMAIL / PASSWORD are configured.
 * Idempotent: skips if the email already exists.
 */
@Component
public class BootstrapAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final BootstrapAdminProperties props;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public BootstrapAdminInitializer(
            BootstrapAdminProperties props,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.props = props;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (isBlank(props.email()) || isBlank(props.password())) {
            return;
        }
        String email = props.email().trim().toLowerCase();
        if (userRepository.existsActiveByEmail(email)) {
            return;
        }

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow(() -> new IllegalStateException("ADMIN role missing"));
        Role userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> new IllegalStateException("USER role missing"));

        User admin = new User(
                email,
                isBlank(props.displayName()) ? "Platform Admin" : props.displayName().trim(),
                passwordEncoder.encode(props.password()),
                false
        );
        admin.markEmailVerified();
        admin.setRoles(Set.of(adminRole, userRole));
        userRepository.save(admin);

        log.info("Bootstrapped initial ADMIN user: {}", email);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
