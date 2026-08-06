package com.nextapply.auth.service;

import com.nextapply.auth.dto.AuthOperationResponse;
import com.nextapply.auth.entity.EmailVerificationToken;
import com.nextapply.auth.repository.EmailVerificationTokenRepository;
import com.nextapply.auth.service.support.OpaqueTokenService;
import com.nextapply.users.entity.User;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final OpaqueTokenService opaqueTokenService;
    private final AuthNotificationService authNotificationService;

    @Value("${app.auth.email-verification-token-expiration-hours:24}")
    private long emailVerificationTokenExpirationHours;

    @Transactional
    public void issueVerificationEmail(User user) {
        if (user.isEmailVerified()) {
            return;
        }

        emailVerificationTokenRepository.deleteAllByUserAndUsedAtIsNull(user);

        String rawToken = opaqueTokenService.generateToken();

        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(user);
        token.setTokenHash(opaqueTokenService.hashToken(rawToken));
        token.setExpiresAt(Instant.now().plusSeconds(emailVerificationTokenExpirationHours * 3600));

        emailVerificationTokenRepository.save(token);
        authNotificationService.sendEmailVerification(user, rawToken);
    }

    @Transactional
    public AuthOperationResponse verifyEmail(String rawToken) {
        Instant now = Instant.now();
        EmailVerificationToken token = findUsableToken(rawToken, now);
        User user = token.getUser();

        user.setEmailVerified(true);
        user.setEmailVerifiedAt(now);
        token.setUsedAt(now);
        emailVerificationTokenRepository.deleteAllByUserAndUsedAtIsNull(user);

        return new AuthOperationResponse(true, "Email verified successfully.");
    }

    @Transactional
    public AuthOperationResponse resendVerificationEmail(User user) {
        if (user.isEmailVerified()) {
            return new AuthOperationResponse(true, "Email is already verified.");
        }

        issueVerificationEmail(user);
        return new AuthOperationResponse(true, "A verification email has been sent.");
    }

    private EmailVerificationToken findUsableToken(String rawToken, Instant now) {
        String tokenHash = opaqueTokenService.hashToken(rawToken);
        EmailVerificationToken token = emailVerificationTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid verification token"));

        if (token.getUsedAt() != null) {
            throw new ResponseStatusException(HttpStatus.GONE, "Verification link has already been used");
        }

        if (!token.getExpiresAt().isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.GONE, "Verification link has expired");
        }

        return token;
    }
}
