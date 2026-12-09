package com.campuspulse.dto;

import java.time.Instant;

public record AuthResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        UserProfileResponse user,
        EmailDeliveryOutcome emailDelivery
) {
    public AuthResponse(
            String accessToken,
            String tokenType,
            Instant expiresAt,
            UserProfileResponse user
    ) {
        this(accessToken, tokenType, expiresAt, user, null);
    }
}
