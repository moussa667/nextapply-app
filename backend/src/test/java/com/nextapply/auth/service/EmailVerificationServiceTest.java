package com.nextapply.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.auth.dto.AuthOperationResponse;
import com.nextapply.auth.entity.EmailVerificationToken;
import com.nextapply.auth.repository.EmailVerificationTokenRepository;
import com.nextapply.auth.service.support.OpaqueTokenService;
import com.nextapply.users.entity.User;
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
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    @Mock
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Mock
    private OpaqueTokenService opaqueTokenService;

    @Mock
    private AuthNotificationService authNotificationService;

    @InjectMocks
    private EmailVerificationService emailVerificationService;

    @Test
    void issueVerificationEmailStoresHashedTokenAndSendsLink() throws Exception {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setEmailVerified(false);

        setField(emailVerificationService, "emailVerificationTokenExpirationHours", 24L);

        when(opaqueTokenService.generateToken()).thenReturn("raw-token");
        when(opaqueTokenService.hashToken("raw-token")).thenReturn("hashed-token");

        emailVerificationService.issueVerificationEmail(user);

        ArgumentCaptor<EmailVerificationToken> captor = ArgumentCaptor.forClass(EmailVerificationToken.class);
        verify(emailVerificationTokenRepository).save(captor.capture());
        verify(authNotificationService).sendEmailVerification(user, "raw-token");

        EmailVerificationToken savedToken = captor.getValue();
        assertEquals(user, savedToken.getUser());
        assertEquals("hashed-token", savedToken.getTokenHash());
        assertTrue(savedToken.getExpiresAt().isAfter(Instant.now()));
    }

    @Test
    void verifyEmailMarksUserVerifiedAndConsumesToken() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmailVerified(false);

        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(user);
        token.setExpiresAt(Instant.now().plusSeconds(60));

        when(opaqueTokenService.hashToken("raw-token")).thenReturn("hashed-token");
        when(emailVerificationTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(token));

        AuthOperationResponse response = emailVerificationService.verifyEmail("raw-token");

        assertTrue(user.isEmailVerified());
        assertTrue(user.getEmailVerifiedAt() != null);
        assertFalse(token.getUsedAt() == null);
        assertEquals("Email verified successfully.", response.message());
        verify(emailVerificationTokenRepository).deleteAllByUserAndUsedAtIsNull(user);
    }

    @Test
    void verifyEmailRejectsExpiredToken() {
        EmailVerificationToken token = new EmailVerificationToken();
        token.setExpiresAt(Instant.now().minusSeconds(10));

        when(opaqueTokenService.hashToken("raw-token")).thenReturn("hashed-token");
        when(emailVerificationTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(token));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> emailVerificationService.verifyEmail("raw-token")
        );

        assertEquals(HttpStatus.GONE, exception.getStatusCode());
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
