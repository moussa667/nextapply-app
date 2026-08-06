package com.nextapply.security;

import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class SuperAdminBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.bootstrap.email:}")
    private String email;

    @Value("${app.admin.bootstrap.password:}")
    private String password;

    @Value("${app.admin.bootstrap.first-name:Super}")
    private String firstName;

    @Value("${app.admin.bootstrap.last-name:Admin}")
    private String lastName;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String normalizedEmail = trimToNull(email);
        String rawPassword = trimToNull(password);

        if (normalizedEmail == null || rawPassword == null) {
            return;
        }

        validateAdminPasswordStrength(rawPassword);

        Instant now = Instant.now();
        User adminUser = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseGet(User::new);

        boolean isNewUser = adminUser.getId() == null;
        adminUser.setEmail(normalizedEmail.toLowerCase());
        adminUser.setFirstName(trimToNull(firstName) == null ? "Super" : firstName.trim());
        adminUser.setLastName(trimToNull(lastName) == null ? "Admin" : lastName.trim());
        adminUser.setPasswordHash(passwordEncoder.encode(rawPassword));
        adminUser.setRole(UserRole.SUPER_ADMIN);
        adminUser.setActive(true);
        adminUser.setSuspended(false);
        adminUser.setSuspendedAt(null);
        adminUser.setEmailVerified(true);
        if (adminUser.getEmailVerifiedAt() == null) {
            adminUser.setEmailVerifiedAt(now);
        }

        userRepository.saveAndFlush(adminUser);

        log.info(
                isNewUser
                        ? "Bootstrapped SUPER_ADMIN account for {}."
                        : "Ensured SUPER_ADMIN privileges for existing account {}.",
                normalizedEmail
        );
    }

    private void validateAdminPasswordStrength(String password) {
        List<String> violations = new ArrayList<>();

        if (password.length() < 12) {
            violations.add("at least 12 characters");
        }
        if (password.chars().noneMatch(Character::isUpperCase)) {
            violations.add("at least one uppercase letter");
        }
        if (password.chars().noneMatch(Character::isLowerCase)) {
            violations.add("at least one lowercase letter");
        }
        if (password.chars().allMatch(Character::isLetter)) {
            violations.add("at least one digit or special character");
        }

        if (!violations.isEmpty()) {
            throw new IllegalStateException(
                    "APP_ADMIN_BOOTSTRAP_PASSWORD does not meet the required security policy. " +
                    "The super admin password must have: " + String.join(", ", violations) + "."
            );
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }
}
