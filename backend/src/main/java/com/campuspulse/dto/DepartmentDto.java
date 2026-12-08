package com.campuspulse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record DepartmentDto(
        UUID id,
        String name,
        String slug,
        String description,
        Instant createdAt
) {
    public record CreateRequest(
            @NotBlank(message = "Department name is required")
            @Size(min = 2, max = 120, message = "Department name must be between 2 and 120 characters")
            String name,

            @NotBlank(message = "Department slug is required")
            @Size(min = 2, max = 80, message = "Department slug must be between 2 and 80 characters")
            String slug,

            @Size(max = 1000, message = "Description must not exceed 1000 characters")
            String description
    ) {
    }

    public record UpdateRequest(
            @NotBlank(message = "Department name is required")
            @Size(min = 2, max = 120, message = "Department name must be between 2 and 120 characters")
            String name,

            @Size(max = 1000, message = "Description must not exceed 1000 characters")
            String description
    ) {
    }
}
