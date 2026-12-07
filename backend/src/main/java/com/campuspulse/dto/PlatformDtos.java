package com.campuspulse.dto;

import com.campuspulse.entity.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class PlatformDtos {

    private PlatformDtos() {
    }

    public record AnnouncementResponse(
            UUID id,
            String title,
            String content,
            String category,
            UUID authorId,
            String authorName,
            Instant publishedAt,
            Instant createdAt
    ) {
    }

    public record CreateAnnouncementRequest(
            @NotBlank(message = "Title is required")
            @Size(min = 3, max = 200, message = "Title must be between 3 and 200 characters")
            String title,

            @NotBlank(message = "Content is required")
            @Size(min = 10, max = 4000, message = "Content must be between 10 and 4000 characters")
            String content,

            @NotBlank(message = "Category is required")
            @Size(max = 60, message = "Category must not exceed 60 characters")
            String category
    ) {
    }

    public record NotificationResponse(
            UUID id,
            String title,
            String message,
            boolean read,
            Instant createdAt
    ) {
    }

    public record NotificationInboxResponse(
            PagedResponse<NotificationResponse> notifications,
            long unreadCount
    ) {
    }

    public record UpdateUserAccessRequest(
            @NotNull(message = "Role is required")
            UserRole role,
            UUID departmentId,
            Boolean active
    ) {
    }

    public record TicketPersonalSummaryResponse(
            long totalTickets,
            long openTickets,
            long resolvedTickets,
            long overdueTickets
    ) {
    }

    public record CategoryStatResponse(
            UUID categoryId,
            String categoryName,
            String categorySlug,
            long count,
            double percentage
    ) {
    }

    public record DepartmentPerformanceResponse(
            UUID departmentId,
            String departmentName,
            long totalTickets,
            long resolvedTickets,
            long overdueTickets,
            Double averageResolutionHours
    ) {
    }

    public record RecurringIssueResponse(
            String categoryName,
            String categorySlug,
            String location,
            long count,
            Instant latestReport,
            List<String> ticketNumbers
    ) {
    }

    public record MonthlyTrendResponse(
            String month,
            long createdCount,
            long resolvedCount
    ) {
    }

    public record AnalyticsSummaryResponse(
            long totalTickets,
            long openTickets,
            long resolvedTickets,
            long overdueTickets,
            Double averageResolutionHours,
            List<CategoryStatResponse> categoryDistribution,
            List<DepartmentPerformanceResponse> departmentPerformance,
            List<RecurringIssueResponse> recurringIssues,
            List<MonthlyTrendResponse> monthlyTrends,
            boolean includesDemoRecords
    ) {
    }
}
