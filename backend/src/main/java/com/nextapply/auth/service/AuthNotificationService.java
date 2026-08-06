package com.nextapply.auth.service;

import com.nextapply.users.entity.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class AuthNotificationService {

    private final String frontendBaseUrl;

    public AuthNotificationService(
            @Value("${app.frontend.base-url:http://localhost:4200}") String frontendBaseUrl
    ) {
        this.frontendBaseUrl = stripTrailingSlash(frontendBaseUrl);
    }

    public void sendEmailVerification(User user, String rawToken) {
        String link = frontendBaseUrl + "/verify-email?token=" + rawToken;
        log.info("Email verification link for {}: {}", user.getEmail(), link);
    }

    public void sendPasswordReset(User user, String rawToken) {
        String link = frontendBaseUrl + "/reset-password?token=" + rawToken;
        log.info("Password reset link for {}: {}", user.getEmail(), link);
    }

    private String stripTrailingSlash(String value) {
        if (value.endsWith("/")) {
            return value.substring(0, value.length() - 1);
        }
        return value;
    }
}
