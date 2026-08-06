package com.nextapply.users.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.auth.dto.AuthOperationResponse;
import com.nextapply.auth.service.EmailVerificationService;
import com.nextapply.auth.service.PasswordResetService;
import com.nextapply.auth.service.RefreshTokenService;
import com.nextapply.users.dto.ChangePasswordRequest;
import com.nextapply.users.dto.CurrentUserResponse;
import com.nextapply.users.dto.UpdateCurrentUserRequest;
import com.nextapply.users.entity.User;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserAccountServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private EmailVerificationService emailVerificationService;

    @Mock
    private PasswordResetService passwordResetService;

    @InjectMocks
    private UserAccountService userAccountService;

    @Test
    void updateCurrentUserResetsVerificationWhenEmailChanges() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("old@example.com");
        user.setEmailVerified(true);
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());

        when(userRepository.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CurrentUserResponse response = userAccountService.updateCurrentUser(
                user,
                new UpdateCurrentUserRequest("Moussa", "Bouare", "new@example.com")
        );

        assertEquals("new@example.com", user.getEmail());
        assertFalse(user.isEmailVerified());
        assertEquals("new@example.com", response.email());
        verify(emailVerificationService).issueVerificationEmail(user);
    }

    @Test
    void changePasswordRevokesSessionsAndResetTokens() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setPasswordHash("old-hash");

        when(passwordEncoder.matches("current-password", "old-hash")).thenReturn(true, false);
        when(passwordEncoder.encode("new-password")).thenReturn("new-hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthOperationResponse response = userAccountService.changePassword(
                user,
                new ChangePasswordRequest("current-password", "new-password", "new-password")
        );

        assertEquals("new-hash", user.getPasswordHash());
        assertTrue(response.success());
        verify(refreshTokenService).revokeAllActiveForUser(user);
        verify(passwordResetService).invalidateOutstandingTokens(user);
        verify(emailVerificationService, never()).issueVerificationEmail(user);
    }
}
