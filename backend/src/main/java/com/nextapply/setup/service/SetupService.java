package com.nextapply.setup.service;

import com.nextapply.setup.dto.SetupAdminRequest;
import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class SetupService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void createFirstAdmin(SetupAdminRequest request) {
        if (userRepository.countByRoleAndActiveTrueAndSuspendedFalse(UserRole.SUPER_ADMIN) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A super admin account already exists. This endpoint is disabled."
            );
        }

        validateStrongPassword(request.password());

        Instant now = Instant.now();
        User admin = new User();
        admin.setEmail(request.email().trim().toLowerCase());
        admin.setFirstName(request.firstName().trim());
        admin.setLastName(request.lastName().trim());
        admin.setPasswordHash(passwordEncoder.encode(request.password()));
        admin.setRole(UserRole.SUPER_ADMIN);
        admin.setActive(true);
        admin.setSuspended(false);
        admin.setEmailVerified(true);
        admin.setEmailVerifiedAt(now);

        userRepository.saveAndFlush(admin);
    }

    private void validateStrongPassword(String password) {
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
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password does not meet security requirements: " + String.join(", ", violations) + "."
            );
        }
    }
}
