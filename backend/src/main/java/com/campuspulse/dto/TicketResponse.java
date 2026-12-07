package com.campuspulse.dto;

import com.campuspulse.entity.TicketImpact;
import com.campuspulse.entity.TicketPriority;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.entity.TicketUrgency;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TicketResponse(
        UUID id,
        String ticketNumber,
        UUID requesterId,
        String requesterName,
        String requesterEmail,
        UUID categoryId,
        String categoryName,
        String categorySlug,
        UUID departmentId,
        String departmentName,
        UUID assignedStaffId,
        String assignedStaffName,
        String title,
        String description,
        String location,
        TicketImpact impact,
        TicketUrgency urgency,
        TicketPriority priority,
        TicketStatus status,
        boolean demo,
        boolean overdue,
        Instant resolutionDeadline,
        Instant resolvedAt,
        Instant createdAt,
        Instant updatedAt,
        List<TicketActionDtos.HistoryItemResponse> history
) {
}
