package com.nextapply.auth.service;

import com.nextapply.auth.dto.AuthResponse;
import com.nextapply.auth.dto.AuthUserResponse;
import com.nextapply.auth.dto.LoginRequest;
import com.nextapply.auth.dto.RefreshRequest;
import com.nextapply.auth.dto.RegisterRequest;
import com.nextapply.security.JwtService;
import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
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

    private final UserRepository userRepository;
    private final RefreshTokenService refreshTokenService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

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
        user.setRole(UserRole.USER);
        user.setEmailVerified(false);
        user.setEmailVerifiedAt(null);
        user.setSuspended(false);

        User savedUser = saveNewUser(user);
        emailVerificationService.issueVerificationEmail(savedUser);
        String refreshToken = refreshTokenService.issue(savedUser);
        String accessToken = jwtService.generateAccessToken(savedUser);

        return toAuthResponse(accessToken, refreshToken, savedUser);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .filter(User::canAuthenticate)
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        Instant now = Instant.now();
        user.setLastLoginAt(now);
        user.setLastSeenAt(now);

        // MVP strategy: keep existing refresh tokens so the same user can stay logged in on multiple devices.
        String refreshToken = refreshTokenService.issue(user);
        String accessToken = jwtService.generateAccessToken(user);

        return toAuthResponse(accessToken, refreshToken, user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        Instant now = Instant.now();
        var currentToken = refreshTokenService.findUsable(request.refreshToken(), now);
        User user = currentToken.getUser();

        currentToken.setRevokedAt(now);
        user.setLastSeenAt(now);
        String nextRefreshToken = refreshTokenService.issue(user);
        String accessToken = jwtService.generateAccessToken(user);

        return toAuthResponse(accessToken, nextRefreshToken, user);
    }

    @Transactional
    public void logout(RefreshRequest request) {
        refreshTokenService.revoke(request.refreshToken());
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

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private AuthResponse toAuthResponse(String accessToken, String refreshToken, User user) {
        return new AuthResponse(accessToken, refreshToken, AuthUserResponse.from(user));
    }
}
