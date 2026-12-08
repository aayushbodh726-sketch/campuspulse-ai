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

    public record CreateUserRequest(
            @NotBlank(message = "Full name is required")
            @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
            String fullName,

            @NotBlank(message = "Email address is required")
            @jakarta.validation.constraints.Email(message = "Please enter a valid email address")
            @jakarta.validation.constraints.Pattern(
                    regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
                    message = "Please enter a valid email address"
            )
            @Size(max = 180, message = "Email must not exceed 180 characters")
            String email,

            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
            @jakarta.validation.constraints.Pattern(
                    regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                    message = "Password must include at least one uppercase letter, one lowercase letter, and one digit"
            )
            String password,

            @NotNull(message = "Role is required")
            UserRole role,

            UUID departmentId
    ) {
    }

    public record AuditLogResponse(
            UUID id,
            UUID actorId,
            String actorEmail,
            String actorRole,
            String action,
            String targetType,
            String targetId,
            String details,
            Instant createdAt
    ) {
    }

    public record AdminDashboardResponse(
            long totalUsers,
            long totalStudents,
            long totalStaff,
            long totalAdmins,
            long activeUsers,
            long verifiedUsers,
            long totalTickets,
            long openTickets,
            long pendingTickets,
            long inProgressTickets,
            long resolvedTickets,
            long criticalTickets,
            long highTickets,
            long criticalAndHighTickets,
            long overdueTickets,
            AnalyticsSummaryResponse analytics,
            List<TicketResponse> recentTickets,
            List<AuditLogResponse> recentAuditLogs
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
