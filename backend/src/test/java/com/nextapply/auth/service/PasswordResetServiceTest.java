package com.nextapply.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.auth.dto.AuthOperationResponse;
import com.nextapply.auth.dto.ResetPasswordRequest;
import com.nextapply.auth.entity.PasswordResetToken;
import com.nextapply.auth.repository.PasswordResetTokenRepository;
import com.nextapply.auth.service.support.OpaqueTokenService;
import com.nextapply.users.entity.User;
import com.nextapply.users.repository.UserRepository;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Mock
    private OpaqueTokenService opaqueTokenService;

    @Mock
    private AuthNotificationService authNotificationService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private PasswordResetService passwordResetService;

    @Test
    void forgotPasswordIssuesTokenForExistingUser() throws Exception {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setActive(true);

        setField(passwordResetService, "passwordResetTokenExpirationMinutes", 30L);

        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(opaqueTokenService.generateToken()).thenReturn("raw-reset-token");
        when(opaqueTokenService.hashToken("raw-reset-token")).thenReturn("hashed-reset-token");

        AuthOperationResponse response = passwordResetService.forgotPassword("USER@example.com");

        assertTrue(response.success());
        verify(authNotificationService).sendPasswordReset(user, "raw-reset-token");

        ArgumentCaptor<PasswordResetToken> captor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(captor.capture());
        assertEquals("hashed-reset-token", captor.getValue().getTokenHash());
    }

    @Test
    void resetPasswordUpdatesHashAndRevokesRefreshTokens() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setPasswordHash("old-hash");

        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setExpiresAt(Instant.now().plusSeconds(120));

        when(opaqueTokenService.hashToken("raw-token")).thenReturn("hashed-token");
        when(passwordResetTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(token));
        when(passwordEncoder.encode("new-password")).thenReturn("new-hash");

        AuthOperationResponse response = passwordResetService.resetPassword(
                new ResetPasswordRequest("raw-token", "new-password", "new-password")
        );

        assertEquals("new-hash", user.getPasswordHash());
        assertTrue(token.getUsedAt() != null);
        assertEquals("Password has been reset successfully.", response.message());
        verify(passwordResetTokenRepository).deleteAllByUserAndUsedAtIsNull(user);
        verify(refreshTokenService).revokeAllActiveForUser(user);
    }

    @Test
    void resetPasswordRejectsExpiredToken() {
        PasswordResetToken token = new PasswordResetToken();
        token.setExpiresAt(Instant.now().minusSeconds(5));

        when(opaqueTokenService.hashToken("raw-token")).thenReturn("hashed-token");
        when(passwordResetTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(token));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> passwordResetService.resetPassword(new ResetPasswordRequest("raw-token", "new-password", "new-password"))
        );

        assertEquals(HttpStatus.GONE, exception.getStatusCode());
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
