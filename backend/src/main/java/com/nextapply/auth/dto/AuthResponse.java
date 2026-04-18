package com.nextapply.auth.dto;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        AuthUserResponse user
) {
}
