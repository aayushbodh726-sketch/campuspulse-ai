package com.campuspulse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Password reset token is required")
        @Size(max = 256, message = "Invalid password reset token")
        String token,

        @NotBlank(message = "New password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Password must include at least one uppercase letter, one lowercase letter, and one digit"
        )
        String newPassword,

        @NotBlank(message = "Please confirm your new password")
        String confirmPassword
) {
}
