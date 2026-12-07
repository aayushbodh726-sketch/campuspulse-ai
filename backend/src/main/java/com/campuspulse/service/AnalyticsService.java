package com.campuspulse.service;

import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.entity.CampusTicket;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.TicketCategory;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.entity.UserRole;
import com.campuspulse.repository.CampusTicketRepository;
import com.campuspulse.repository.DepartmentRepository;
import com.campuspulse.security.UserPrincipal;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private static final Set<TicketStatus> OPEN_STATUSES = EnumSet.of(
            TicketStatus.SUBMITTED,
            TicketStatus.ACKNOWLEDGED,
            TicketStatus.IN_PROGRESS,
            TicketStatus.REOPENED
    );

    private static final Set<TicketStatus> RESOLVED_STATUSES = EnumSet.of(
            TicketStatus.RESOLVED,
            TicketStatus.CLOSED
    );

    private static final Set<TicketStatus> TERMINAL_STATUSES = EnumSet.of(
            TicketStatus.RESOLVED,
            TicketStatus.CLOSED,
            TicketStatus.CANCELLED
    );

    private final CampusTicketRepository ticketRepository;
    private final DepartmentRepository departmentRepository;

    public AnalyticsService(
            CampusTicketRepository ticketRepository,
            DepartmentRepository departmentRepository
    ) {
        this.ticketRepository = ticketRepository;
        this.departmentRepository = departmentRepository;
    }

    @Transactional(readOnly = true)
    public PlatformDtos.AnalyticsSummaryResponse getAnalyticsSummary(
            UserPrincipal principal,
            boolean includeDemo
    ) {
        if (principal.getRole() == UserRole.STUDENT) {
            throw new AccessDeniedException("Analytics are only available to staff and administrators");
        }
        if (principal.getRole() == UserRole.STAFF && principal.getDepartmentId() == null) {
            throw new AccessDeniedException("Staff analytics require an assigned department");
        }

        List<CampusTicket> allTickets = ticketRepository.findAllByOrderByCreatedAtDesc();
        List<CampusTicket> scopedTickets = allTickets.stream()
                .filter(ticket -> includeDemo || !ticket.isDemo())
                .filter(ticket -> principal.getRole() == UserRole.ADMIN
                        || ticket.getDepartment().getId().equals(principal.getDepartmentId()))
                .toList();

        Instant now = Instant.now();
        long totalTickets = scopedTickets.size();
        long openTickets = scopedTickets.stream()
                .filter(t -> OPEN_STATUSES.contains(t.getStatus()))
                .count();
        long resolvedTickets = scopedTickets.stream()
                .filter(t -> RESOLVED_STATUSES.contains(t.getStatus()))
                .count();
        long overdueTickets = scopedTickets.stream()
                .filter(t -> !TERMINAL_STATUSES.contains(t.getStatus())
                        && t.getResolutionDeadline() != null
                        && t.getResolutionDeadline().isBefore(now))
                .count();

        Double averageResolutionHours = calculateAverageResolutionHours(scopedTickets);
        List<PlatformDtos.CategoryStatResponse> categoryDistribution = buildCategoryDistribution(scopedTickets, totalTickets);
        List<PlatformDtos.DepartmentPerformanceResponse> departmentPerformance = buildDepartmentPerformance(
                principal, scopedTickets, now
        );
        List<PlatformDtos.RecurringIssueResponse> recurringIssues = detectRecurringIssues(scopedTickets, now);
        List<PlatformDtos.MonthlyTrendResponse> monthlyTrends = buildMonthlyTrends(scopedTickets, now);

        return new PlatformDtos.AnalyticsSummaryResponse(
                totalTickets,
                openTickets,
                resolvedTickets,
                overdueTickets,
                averageResolutionHours,
                categoryDistribution,
                departmentPerformance,
                recurringIssues,
                monthlyTrends,
                includeDemo
        );
    }

    private Double calculateAverageResolutionHours(List<CampusTicket> tickets) {
        List<Double> durations = tickets.stream()
                .filter(t -> t.getResolvedAt() != null && t.getCreatedAt() != null)
                .map(t -> Duration.between(t.getCreatedAt(), t.getResolvedAt()).toMinutes() / 60.0)
                .filter(hours -> hours >= 0)
                .toList();

        if (durations.isEmpty()) {
            return null;
        }

        double average = durations.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        return Math.round(average * 10.0) / 10.0;
    }

    private List<PlatformDtos.CategoryStatResponse> buildCategoryDistribution(
            List<CampusTicket> scopedTickets,
            long totalTickets
    ) {
        if (scopedTickets.isEmpty()) {
            return List.of();
        }

        Map<UUID, List<CampusTicket>> byCategory = scopedTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getCategory().getId()));

        return byCategory.values().stream()
                .map(group -> {
                    TicketCategory cat = group.get(0).getCategory();
                    long count = group.size();
                    double percentage = totalTickets > 0
                            ? Math.round((count * 1000.0) / totalTickets) / 10.0
                            : 0.0;
                    return new PlatformDtos.CategoryStatResponse(
                            cat.getId(),
                            cat.getName(),
                            cat.getSlug(),
                            count,
                            percentage
                    );
                })
                .sorted(Comparator.comparingLong(PlatformDtos.CategoryStatResponse::count).reversed()
                        .thenComparing(PlatformDtos.CategoryStatResponse::categoryName))
                .toList();
    }

    private List<PlatformDtos.DepartmentPerformanceResponse> buildDepartmentPerformance(
            UserPrincipal principal,
            List<CampusTicket> scopedTickets,
            Instant now
    ) {
        List<Department> departments = departmentRepository.findAll(Sort.by(Sort.Direction.ASC, "name"))
                .stream()
                .filter(dept -> principal.getRole() == UserRole.ADMIN
                        || dept.getId().equals(principal.getDepartmentId()))
                .toList();

        Map<UUID, List<CampusTicket>> byDept = scopedTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getDepartment().getId()));

        return departments.stream()
                .map(dept -> {
                    List<CampusTicket> deptTickets = byDept.getOrDefault(dept.getId(), List.of());
                    long total = deptTickets.size();
                    long resolved = deptTickets.stream()
                            .filter(t -> RESOLVED_STATUSES.contains(t.getStatus()))
                            .count();
                    long overdue = deptTickets.stream()
                            .filter(t -> !TERMINAL_STATUSES.contains(t.getStatus())
                                    && t.getResolutionDeadline() != null
                                    && t.getResolutionDeadline().isBefore(now))
                            .count();
                    Double avgHours = calculateAverageResolutionHours(deptTickets);
                    return new PlatformDtos.DepartmentPerformanceResponse(
                            dept.getId(),
                            dept.getName(),
                            total,
                            resolved,
                            overdue,
                            avgHours
                    );
                })
                .toList();
    }

    private List<PlatformDtos.RecurringIssueResponse> detectRecurringIssues(
            List<CampusTicket> scopedTickets,
            Instant now
    ) {
        Instant windowStart = now.minus(90, ChronoUnit.DAYS);

        Map<String, List<CampusTicket>> grouped = scopedTickets.stream()
                .filter(t -> t.getStatus() != TicketStatus.CANCELLED)
                .filter(t -> t.getCreatedAt() != null && !t.getCreatedAt().isBefore(windowStart))
                .collect(Collectors.groupingBy(t ->
                        t.getCategory().getSlug() + "|" + t.getLocation().trim().toLowerCase(Locale.ROOT)
                ));

        return grouped.values().stream()
                .filter(group -> group.size() >= 2)
                .map(group -> {
                    CampusTicket latest = group.stream()
                            .max(Comparator.comparing(CampusTicket::getCreatedAt))
                            .orElse(group.get(0));
                    List<String> numbers = group.stream()
                            .map(CampusTicket::getTicketNumber)
                            .toList();
                    return new PlatformDtos.RecurringIssueResponse(
                            latest.getCategory().getName(),
                            latest.getCategory().getSlug(),
                            latest.getLocation(),
                            group.size(),
                            latest.getCreatedAt(),
                            numbers
                    );
                })
                .sorted(Comparator.comparingLong(PlatformDtos.RecurringIssueResponse::count).reversed()
                        .thenComparing(PlatformDtos.RecurringIssueResponse::latestReport, Comparator.reverseOrder()))
                .limit(10)
                .toList();
    }

    private List<PlatformDtos.MonthlyTrendResponse> buildMonthlyTrends(
            List<CampusTicket> scopedTickets,
            Instant now
    ) {
        YearMonth currentMonth = YearMonth.from(now.atZone(ZoneOffset.UTC));
        Map<YearMonth, long[]> buckets = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            buckets.put(currentMonth.minusMonths(i), new long[]{0L, 0L});
        }

        for (CampusTicket ticket : scopedTickets) {
            if (ticket.getCreatedAt() != null) {
                YearMonth createdMonth = YearMonth.from(ticket.getCreatedAt().atZone(ZoneOffset.UTC));
                long[] counts = buckets.get(createdMonth);
                if (counts != null) {
                    counts[0]++;
                }
            }
            if (ticket.getResolvedAt() != null) {
                YearMonth resolvedMonth = YearMonth.from(ticket.getResolvedAt().atZone(ZoneOffset.UTC));
                long[] counts = buckets.get(resolvedMonth);
                if (counts != null) {
                    counts[1]++;
                }
            }
        }

        List<PlatformDtos.MonthlyTrendResponse> trends = new ArrayList<>();
        buckets.forEach((month, counts) -> trends.add(
                new PlatformDtos.MonthlyTrendResponse(month.toString(), counts[0], counts[1])
        ));
        return trends;
    }
}
