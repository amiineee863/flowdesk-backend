package com.flowdesk.backend.dto.auth;

import java.time.Instant;

public record AuthResponse(String token, String tokenType, Instant expiresAt, CurrentUserResponse user) {

    public AuthResponse(String token, Instant expiresAt, CurrentUserResponse user) {
        this(token, "Bearer", expiresAt, user);
    }
}
