package com.campuspulse.mapper;

import com.campuspulse.dto.TicketActionDtos;
import com.campuspulse.dto.TicketResponse;
import com.campuspulse.entity.CampusTicket;
import com.campuspulse.entity.TicketHistory;
import com.campuspulse.entity.TicketStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class TicketMapper {

    public TicketResponse toSummaryResponse(CampusTicket ticket) {
        return toResponse(ticket, List.of());
    }

    public TicketResponse toDetailResponse(CampusTicket ticket, List<TicketHistory> historyItems) {
        List<TicketActionDtos.HistoryItemResponse> mappedHistory = historyItems.stream()
                .map(this::toHistoryResponse)
                .toList();
        return toResponse(ticket, mappedHistory);
    }

    public TicketActionDtos.HistoryItemResponse toHistoryResponse(TicketHistory history) {
        return new TicketActionDtos.HistoryItemResponse(
                history.getId(),
                history.getActor().getId(),
                history.getActor().getFullName(),
                history.getActor().getRole(),
                history.getPreviousStatus(),
                history.getNewStatus(),
                history.getNote(),
                history.getCreatedAt()
        );
    }

    private TicketResponse toResponse(CampusTicket ticket, List<TicketActionDtos.HistoryItemResponse> history) {
        boolean terminal = ticket.getStatus() == TicketStatus.RESOLVED
                || ticket.getStatus() == TicketStatus.CLOSED
                || ticket.getStatus() == TicketStatus.CANCELLED;
        boolean overdue = !terminal
                && ticket.getResolutionDeadline() != null
                && ticket.getResolutionDeadline().isBefore(Instant.now());

        return new TicketResponse(
                ticket.getId(),
                ticket.getTicketNumber(),
                ticket.getRequester().getId(),
                ticket.getRequester().getFullName(),
                ticket.getRequester().getEmail(),
                ticket.getCategory().getId(),
                ticket.getCategory().getName(),
                ticket.getCategory().getSlug(),
                ticket.getDepartment().getId(),
                ticket.getDepartment().getName(),
                ticket.getAssignedStaff() != null ? ticket.getAssignedStaff().getId() : null,
                ticket.getAssignedStaff() != null ? ticket.getAssignedStaff().getFullName() : null,
                ticket.getTitle(),
                ticket.getDescription(),
                ticket.getLocation(),
                ticket.getImpact(),
                ticket.getUrgency(),
                ticket.getPriority(),
                ticket.getStatus(),
                ticket.isDemo(),
                overdue,
                ticket.getResolutionDeadline(),
                ticket.getResolvedAt(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt(),
                history
        );
    }
}
