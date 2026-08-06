package com.nextapply.auth.service;

import com.nextapply.auth.dto.AuthOperationResponse;
import com.nextapply.auth.dto.ResetPasswordRequest;
import com.nextapply.auth.entity.PasswordResetToken;
import com.nextapply.auth.repository.PasswordResetTokenRepository;
import com.nextapply.auth.service.support.OpaqueTokenService;
import com.nextapply.users.entity.User;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final String GENERIC_FORGOT_PASSWORD_MESSAGE =
            "If an account exists for this email, a password reset link has been sent.";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final OpaqueTokenService opaqueTokenService;
    private final AuthNotificationService authNotificationService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    @Value("${app.auth.password-reset-token-expiration-minutes:30}")
    private long passwordResetTokenExpirationMinutes;

    @Transactional
    public AuthOperationResponse forgotPassword(String email) {
        userRepository.findByEmailIgnoreCase(normalizeEmail(email))
                .filter(User::isActive)
                .ifPresent(this::issuePasswordResetLink);

        return new AuthOperationResponse(true, GENERIC_FORGOT_PASSWORD_MESSAGE);
    }

    @Transactional
    public AuthOperationResponse resetPassword(ResetPasswordRequest request) {
        validatePasswordConfirmation(request.newPassword(), request.confirmPassword());

        Instant now = Instant.now();
        PasswordResetToken token = findUsableToken(request.token(), now);
        User user = token.getUser();

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        token.setUsedAt(now);
        passwordResetTokenRepository.deleteAllByUserAndUsedAtIsNull(user);
        refreshTokenService.revokeAllActiveForUser(user);

        return new AuthOperationResponse(true, "Password has been reset successfully.");
    }

    @Transactional
    public void invalidateOutstandingTokens(User user) {
        passwordResetTokenRepository.deleteAllByUserAndUsedAtIsNull(user);
    }

    private void issuePasswordResetLink(User user) {
        passwordResetTokenRepository.deleteAllByUserAndUsedAtIsNull(user);

        String rawToken = opaqueTokenService.generateToken();

        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(opaqueTokenService.hashToken(rawToken));
        token.setExpiresAt(Instant.now().plus(passwordResetTokenExpirationMinutes, ChronoUnit.MINUTES));

        passwordResetTokenRepository.save(token);
        authNotificationService.sendPasswordReset(user, rawToken);
    }

    private PasswordResetToken findUsableToken(String rawToken, Instant now) {
        String tokenHash = opaqueTokenService.hashToken(rawToken);
        PasswordResetToken token = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid password reset token"));

        if (token.getUsedAt() != null) {
            throw new ResponseStatusException(HttpStatus.GONE, "Password reset link has already been used");
        }

        if (!token.getExpiresAt().isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.GONE, "Password reset link has expired");
        }

        return token;
    }

    private void validatePasswordConfirmation(String newPassword, String confirmPassword) {
        if (!newPassword.equals(confirmPassword)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match");
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
