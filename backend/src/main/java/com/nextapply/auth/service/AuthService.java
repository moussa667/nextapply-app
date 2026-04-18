package com.nextapply.auth.service;

import com.nextapply.auth.dto.AuthResponse;
import com.nextapply.auth.dto.AuthUserResponse;
import com.nextapply.auth.dto.LoginRequest;
import com.nextapply.auth.dto.RefreshRequest;
import com.nextapply.auth.dto.RegisterRequest;
import com.nextapply.auth.entity.RefreshToken;
import com.nextapply.auth.repository.RefreshTokenRepository;
import com.nextapply.security.JwtService;
import com.nextapply.users.entity.User;
import com.nextapply.users.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int REFRESH_TOKEN_BYTES = 64;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${app.auth.refresh-token-expiration-days:30}")
    private long refreshTokenExpirationDays;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        validatePasswordConfirmation(request);

        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());

        User savedUser = saveNewUser(user);
        String refreshToken = createRefreshToken(savedUser);
        String accessToken = jwtService.generateAccessToken(savedUser);

        return toAuthResponse(accessToken, refreshToken, savedUser);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .filter(User::isActive)
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        // MVP strategy: keep existing refresh tokens so the same user can stay logged in on multiple devices.
        String refreshToken = createRefreshToken(user);
        String accessToken = jwtService.generateAccessToken(user);

        return toAuthResponse(accessToken, refreshToken, user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        Instant now = Instant.now();
        RefreshToken currentToken = findUsableRefreshToken(request.refreshToken(), now);
        User user = currentToken.getUser();

        currentToken.setRevokedAt(now);
        String nextRefreshToken = createRefreshToken(user);
        String accessToken = jwtService.generateAccessToken(user);

        return toAuthResponse(accessToken, nextRefreshToken, user);
    }

    @Transactional
    public void logout(RefreshRequest request) {
        String tokenHash = hashRefreshToken(request.refreshToken());
        refreshTokenRepository.findByTokenHash(tokenHash)
                .filter(refreshToken -> refreshToken.getRevokedAt() == null)
                .ifPresent(refreshToken -> refreshToken.setRevokedAt(Instant.now()));
    }

    private void validatePasswordConfirmation(RegisterRequest request) {
        if (!request.password().equals(request.confirmPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match");
        }
    }

    private User saveNewUser(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered", exception);
        }
    }

    private RefreshToken findUsableRefreshToken(String rawToken, Instant now) {
        String tokenHash = hashRefreshToken(rawToken);
        return refreshTokenRepository.findByTokenHash(tokenHash)
                .filter(refreshToken -> refreshToken.getRevokedAt() == null)
                .filter(refreshToken -> refreshToken.getExpiresAt().isAfter(now))
                .filter(refreshToken -> refreshToken.getUser().isActive())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
    }

    private String createRefreshToken(User user) {
        String rawToken = generateOpaqueToken();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(hashRefreshToken(rawToken));
        refreshToken.setExpiresAt(Instant.now().plus(refreshTokenExpirationDays, ChronoUnit.DAYS));

        refreshTokenRepository.save(refreshToken);
        return rawToken;
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashRefreshToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private AuthResponse toAuthResponse(String accessToken, String refreshToken, User user) {
        return new AuthResponse(accessToken, refreshToken, AuthUserResponse.from(user));
    }
}
