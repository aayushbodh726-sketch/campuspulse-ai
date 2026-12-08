package com.campuspulse.dto;

import com.campuspulse.entity.UserRole;

import java.time.Instant;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String fullName,
        String email,
        UserRole role,
        UUID departmentId,
        String departmentName,
        boolean active,
        boolean emailVerified,
        Instant emailVerifiedAt,
        Instant createdAt
) {
}
