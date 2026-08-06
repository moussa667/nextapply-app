package com.nextapply.auth.service;

import com.nextapply.auth.entity.RefreshToken;
import com.nextapply.auth.repository.RefreshTokenRepository;
import com.nextapply.auth.service.support.OpaqueTokenService;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final OpaqueTokenService opaqueTokenService;

    @Value("${app.auth.refresh-token-expiration-days:30}")
    private long refreshTokenExpirationDays;

    @Transactional
    public String issue(User user) {
        String rawToken = opaqueTokenService.generateToken();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(opaqueTokenService.hashToken(rawToken));
        refreshToken.setExpiresAt(Instant.now().plus(refreshTokenExpirationDays, ChronoUnit.DAYS));

        refreshTokenRepository.save(refreshToken);
        return rawToken;
    }

    @Transactional(readOnly = true)
    public RefreshToken findUsable(String rawToken, Instant now) {
        String tokenHash = opaqueTokenService.hashToken(rawToken);
        return refreshTokenRepository.findByTokenHash(tokenHash)
                .filter(refreshToken -> refreshToken.getRevokedAt() == null)
                .filter(refreshToken -> refreshToken.getExpiresAt().isAfter(now))
                .filter(refreshToken -> refreshToken.getUser().canAuthenticate())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
    }

    @Transactional
    public void revoke(String rawToken) {
        String tokenHash = opaqueTokenService.hashToken(rawToken);
        refreshTokenRepository.findByTokenHash(tokenHash)
                .filter(refreshToken -> refreshToken.getRevokedAt() == null)
                .ifPresent(refreshToken -> refreshToken.setRevokedAt(Instant.now()));
    }

    @Transactional
    public void revokeAllActiveForUser(User user) {
        Instant now = Instant.now();
        refreshTokenRepository.findAllByUserAndRevokedAtIsNullAndExpiresAtAfter(user, now)
                .forEach(refreshToken -> refreshToken.setRevokedAt(now));
    }
}
