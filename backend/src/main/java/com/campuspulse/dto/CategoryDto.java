package com.campuspulse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CategoryDto(
        UUID id,
        String name,
        String slug,
        UUID departmentId,
        String departmentName
) {
    public record CreateRequest(
            @NotBlank(message = "Category name is required")
            @Size(min = 2, max = 120, message = "Category name must be between 2 and 120 characters")
            String name,

            @NotBlank(message = "Category slug is required")
            @Size(min = 2, max = 80, message = "Category slug must be between 2 and 80 characters")
            String slug,

            @NotNull(message = "Department ID is required")
            UUID departmentId
    ) {
    }

    public record UpdateRequest(
            @NotBlank(message = "Category name is required")
            @Size(min = 2, max = 120, message = "Category name must be between 2 and 120 characters")
            String name,

            @NotNull(message = "Department ID is required")
            UUID departmentId
    ) {
    }
}
