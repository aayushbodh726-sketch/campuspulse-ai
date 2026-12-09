package com.campuspulse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifyEmailRequest(
        @NotBlank(message = "Email verification token is required")
        @Size(max = 256, message = "Invalid email verification token")
        String token
) {
}
