package com.nextapply.users.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
import com.nextapply.users.enums.UserRole;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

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

    @Mock
    private UserDataDeletionService userDataDeletionService;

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
                new UpdateCurrentUserRequest("Moussa", "Bouare", "new@example.com", null, null, null)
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

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setPasswordHash("old-hash");

        when(passwordEncoder.matches("wrong-password", "old-hash")).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> userAccountService.changePassword(
                        user,
                        new ChangePasswordRequest("wrong-password", "new-password", "new-password")
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void deleteCurrentUserRemovesTheAccount() {
        User user = new User();
        user.setId(UUID.randomUUID());

        doNothing().when(userRepository).delete(user);

        AuthOperationResponse response = userAccountService.deleteCurrentUser(user);

        assertTrue(response.success());
        verify(userDataDeletionService).deleteOwnedData(user);
        verify(userRepository).delete(user);
        verify(userRepository, times(1)).flush();
    }

    @Test
    void deleteCurrentUserRejectsDeletingLastActiveSuperAdmin() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setRole(UserRole.SUPER_ADMIN);

        when(userRepository.countByRoleAndActiveTrueAndSuspendedFalse(UserRole.SUPER_ADMIN)).thenReturn(1L);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> userAccountService.deleteCurrentUser(user)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(userRepository, never()).delete(user);
    }
}
