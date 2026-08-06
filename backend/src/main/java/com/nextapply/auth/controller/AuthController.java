package com.nextapply.auth.controller;

import com.nextapply.auth.dto.AuthResponse;
import com.nextapply.auth.dto.AuthOperationResponse;
import com.nextapply.auth.dto.ForgotPasswordRequest;
import com.nextapply.auth.dto.LoginRequest;
import com.nextapply.auth.dto.RefreshRequest;
import com.nextapply.auth.dto.RegisterRequest;
import com.nextapply.auth.dto.ResetPasswordRequest;
import com.nextapply.auth.service.EmailVerificationService;
import com.nextapply.auth.service.AuthService;
import com.nextapply.auth.service.PasswordResetService;
import com.nextapply.users.entity.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request);
    }

    @GetMapping("/verify-email")
    public AuthOperationResponse verifyEmail(@RequestParam String token) {
        return emailVerificationService.verifyEmail(token);
    }

    @PostMapping("/resend-verification-email")
    public AuthOperationResponse resendVerificationEmail(@AuthenticationPrincipal User currentUser) {
        return emailVerificationService.resendVerificationEmail(currentUser);
    }

    @PostMapping("/forgot-password")
    public AuthOperationResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return passwordResetService.forgotPassword(request.email());
    }

    @PostMapping("/reset-password")
    public AuthOperationResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return passwordResetService.resetPassword(request);
    }
}
