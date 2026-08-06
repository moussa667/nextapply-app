package com.nextapply.auth.dto;

public record AuthOperationResponse(
        boolean success,
        String message
) {
}
