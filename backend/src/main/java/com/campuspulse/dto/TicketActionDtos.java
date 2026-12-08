package com.campuspulse.dto;

import com.campuspulse.entity.TicketPriority;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.entity.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class TicketActionDtos {

    private TicketActionDtos() {
    }

    public record UpdateStatusRequest(
            @NotNull(message = "Next status is required")
            TicketStatus status,

            @Size(max = 1000, message = "Note must not exceed 1000 characters")
            String note
    ) {
    }

    public record AssignStaffRequest(
            @NotNull(message = "Staff user ID is required")
            UUID staffId,

            @Size(max = 500, message = "Note must not exceed 500 characters")
            String note
    ) {
    }

    public record TriageTicketRequest(
            TicketPriority priority,
            UUID departmentId,
            UUID categoryId,

            @Size(max = 500, message = "Note must not exceed 500 characters")
            String note
    ) {
    }

    public record AddCommentRequest(
            @NotBlank(message = "Comment cannot be blank")
            @Size(min = 2, max = 1000, message = "Comment must be between 2 and 1000 characters")
            String note
    ) {
    }

    public record HistoryItemResponse(
            UUID id,
            UUID actorId,
            String actorName,
            UserRole actorRole,
            TicketStatus previousStatus,
            TicketStatus newStatus,
            String note,
            Instant createdAt
    ) {
    }
}
