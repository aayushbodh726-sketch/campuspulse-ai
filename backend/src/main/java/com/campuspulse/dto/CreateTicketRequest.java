package com.campuspulse.dto;

import com.campuspulse.entity.TicketImpact;
import com.campuspulse.entity.TicketUrgency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateTicketRequest(
        @NotNull(message = "Category is required")
        UUID categoryId,

        @NotBlank(message = "Title is required")
        @Size(min = 5, max = 200, message = "Title must be between 5 and 200 characters")
        String title,

        @NotBlank(message = "Description is required")
        @Size(min = 15, max = 3000, message = "Description must be between 15 and 3000 characters")
        String description,

        @NotBlank(message = "Location is required")
        @Size(min = 2, max = 200, message = "Location must be between 2 and 200 characters")
        String location,

        @NotNull(message = "Impact level is required")
        TicketImpact impact,

        @NotNull(message = "Urgency level is required")
        TicketUrgency urgency
) {
}
