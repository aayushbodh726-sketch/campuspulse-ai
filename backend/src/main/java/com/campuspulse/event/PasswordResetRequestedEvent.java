package com.campuspulse.event;

public record PasswordResetRequestedEvent(
        String email,
        String fullName,
        String rawResetToken
) {
}
