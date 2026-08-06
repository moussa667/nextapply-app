package com.nextapply.users.service;

import com.nextapply.auth.dto.AuthOperationResponse;
import com.nextapply.auth.service.EmailVerificationService;
import com.nextapply.auth.service.PasswordResetService;
import com.nextapply.auth.service.RefreshTokenService;
import com.nextapply.shared.text.SkillTextSupport;
import com.nextapply.users.dto.ChangePasswordRequest;
import com.nextapply.users.dto.CurrentUserResponse;
import com.nextapply.users.dto.UpdateCurrentUserRequest;
import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import com.nextapply.users.repository.UserRepository;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class UserAccountService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;
    private final UserDataDeletionService userDataDeletionService;

    @Transactional
    public CurrentUserResponse updateCurrentUser(User currentUser, UpdateCurrentUserRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        boolean emailChanged = !currentUser.getEmail().equalsIgnoreCase(normalizedEmail);

        if (emailChanged && userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }

        currentUser.setFirstName(request.firstName().trim());
        currentUser.setLastName(request.lastName().trim());
        currentUser.setEmail(normalizedEmail);
        currentUser.setMainSkills(normalizeSkillList(request.mainSkills(), 20));
        currentUser.setProfessionalTitle(SkillTextSupport.normalizePlainText(request.professionalTitle()));
        currentUser.setProfessionalSummary(SkillTextSupport.normalizePlainText(request.professionalSummary()));

        if (emailChanged) {
            currentUser.setEmailVerified(false);
            currentUser.setEmailVerifiedAt(null);
        }

        User savedUser = save(currentUser);

        if (emailChanged) {
            emailVerificationService.issueVerificationEmail(savedUser);
        }

        return CurrentUserResponse.from(savedUser);
    }

    @Transactional
    public AuthOperationResponse changePassword(User currentUser, ChangePasswordRequest request) {
        validatePasswordConfirmation(request.newPassword(), request.confirmPassword());

        if (!passwordEncoder.matches(request.currentPassword(), currentUser.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }

        if (passwordEncoder.matches(request.newPassword(), currentUser.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be different");
        }

        currentUser.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        save(currentUser);
        refreshTokenService.revokeAllActiveForUser(currentUser);
        passwordResetService.invalidateOutstandingTokens(currentUser);

        return new AuthOperationResponse(true, "Password changed successfully. Please sign in again.");
    }

    @Transactional
    public AuthOperationResponse deleteCurrentUser(User currentUser) {
        if (currentUser.getRole() == UserRole.SUPER_ADMIN
                && userRepository.countByRoleAndActiveTrueAndSuspendedFalse(UserRole.SUPER_ADMIN) <= 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete the last active SUPER_ADMIN account"
            );
        }

        userDataDeletionService.deleteOwnedData(currentUser);
        userRepository.delete(currentUser);
        userRepository.flush();
        return new AuthOperationResponse(true, "Account deleted successfully.");
    }

    private User save(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered", exception);
        }
    }

    private void validatePasswordConfirmation(String newPassword, String confirmPassword) {
        if (!newPassword.equals(confirmPassword)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match");
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private java.util.List<String> normalizeSkillList(java.util.List<String> rawSkills, int maxCount) {
        try {
            return SkillTextSupport.normalizeSkillList(rawSkills, maxCount);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Too many skills provided", exception);
        }
    }
}
