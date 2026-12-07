package com.campuspulse.service;

import com.campuspulse.dto.AssistantDtos;
import com.campuspulse.dto.CategoryDto;
import com.campuspulse.dto.DepartmentDto;
import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.dto.TicketResponse;
import com.campuspulse.entity.CampusFaq;
import com.campuspulse.entity.UserRole;
import com.campuspulse.repository.CampusFaqRepository;
import com.campuspulse.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AssistantService {

    private final CampusFaqRepository faqRepository;
    private final ReferenceDataService referenceDataService;
    private final TicketService ticketService;
    private final AnalyticsService analyticsService;
    private final GeminiGateway geminiGateway;

    public AssistantService(
            CampusFaqRepository faqRepository,
            ReferenceDataService referenceDataService,
            TicketService ticketService,
            AnalyticsService analyticsService,
            GeminiGateway geminiGateway
    ) {
        this.faqRepository = faqRepository;
        this.referenceDataService = referenceDataService;
        this.ticketService = ticketService;
        this.analyticsService = analyticsService;
        this.geminiGateway = geminiGateway;
    }

    @Transactional(readOnly = true)
    public List<AssistantDtos.FaqResponse> listFaqs() {
        return faqRepository.findAllByOrderByCategoryAsc().stream()
                .map(faq -> new AssistantDtos.FaqResponse(
                        faq.getId(),
                        faq.getQuestion(),
                        faq.getAnswer(),
                        faq.getCategory()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public AssistantDtos.AskResponse ask(AssistantDtos.AskRequest request, UserPrincipal principal) {
        List<CampusFaq> faqs = faqRepository.findAllByOrderByCategoryAsc();
        List<DepartmentDto> departments = referenceDataService.listDepartments();
        List<CategoryDto> categories = referenceDataService.listCategories();

        PlatformDtos.TicketPersonalSummaryResponse summary = ticketService.getPersonalSummary(principal, false);
        PagedResponse<TicketResponse> recentTickets = ticketService.listTickets(
                principal, null, null, null, null, null, false, 0, 5
        );

        StringBuilder context = new StringBuilder();
        context.append("ROLE & PERSONA:\n");
        context.append("You are CampusPulse AI, a grounded campus issue-reporting and operations assistant.\n");
        context.append("Respond concisely (2-4 short paragraphs or bullet points) in clear, helpful plain language.\n\n");

        context.append("STRICT SAFETY & GROUNDING RULES:\n");
        context.append("1. Answer strictly using the verified university FAQs, category routing rules, SLA policy, and authorized ticket data below.\n");
        context.append("2. Never invent ticket numbers, SLA durations, staff names, or university policies not stated in the context.\n");
        context.append("3. Never claim to have created, modified, or closed tickets, or changed user roles; instruct the user to use the UI forms and confirm actions directly.\n");
        context.append("4. If the user describes an immediate life-safety, fire, medical, or live security emergency, advise them to contact Campus Security or emergency services immediately.\n\n");

        context.append("SLA PRIORITY POLICY:\n");
        context.append("- CRITICAL: 4 hours (urgent Campus Safety issues)\n");
        context.append("- HIGH: 24 hours (urgent requests or campus/many-student impact)\n");
        context.append("- MEDIUM: 72 hours (soon urgency or small-group impact)\n");
        context.append("- LOW: 120 hours (routine individual issues)\n\n");

        if (!departments.isEmpty() || !categories.isEmpty()) {
            context.append("DEPARTMENTS & CATEGORY ROUTING:\n");
            for (DepartmentDto dept : departments) {
                context.append("- Department: ").append(dept.name());
                if (dept.description() != null && !dept.description().isBlank()) {
                    context.append(" — ").append(dept.description());
                }
                context.append("\n");
            }
            for (CategoryDto cat : categories) {
                context.append("- Category '").append(cat.name()).append("' routes to ")
                        .append(cat.departmentName()).append("\n");
            }
            context.append("\n");
        }

        if (!faqs.isEmpty()) {
            context.append("VERIFIED UNIVERSITY FAQs:\n");
            for (CampusFaq faq : faqs) {
                context.append("Q [").append(faq.getCategory()).append("]: ")
                        .append(faq.getQuestion()).append("\n")
                        .append("A: ").append(faq.getAnswer()).append("\n\n");
            }
        }

        context.append("AUTHORIZED USER CONTEXT (Strictly scoped to ").append(principal.getRole()).append("):\n");
        context.append("- User: ").append(principal.getFullName()).append(" (").append(principal.getRole()).append(")\n");
        context.append("- Summary counts: total=").append(summary.totalTickets())
                .append(", open=").append(summary.openTickets())
                .append(", resolved=").append(summary.resolvedTickets())
                .append(", overdue=").append(summary.overdueTickets()).append("\n");

        if (!recentTickets.content().isEmpty()) {
            context.append("- Recent accessible tickets:\n");
            for (TicketResponse t : recentTickets.content()) {
                context.append("  * ").append(t.ticketNumber())
                        .append(" | ").append(t.title())
                        .append(" | status=").append(t.status())
                        .append(" | priority=").append(t.priority())
                        .append(" | dept=").append(t.departmentName())
                        .append(" | location=").append(t.location())
                        .append(t.overdue() ? " | OVERDUE" : "")
                        .append("\n");
            }
        } else {
            context.append("- Recent accessible tickets: none\n");
        }

        if (principal.getRole() == UserRole.STAFF || principal.getRole() == UserRole.ADMIN) {
            PlatformDtos.AnalyticsSummaryResponse analytics = analyticsService.getAnalyticsSummary(principal, false);
            if (!analytics.recurringIssues().isEmpty()) {
                context.append("- Recurring 90-day issue clusters:\n");
                for (PlatformDtos.RecurringIssueResponse issue : analytics.recurringIssues()) {
                    context.append("  * ").append(issue.categoryName())
                            .append(" at ").append(issue.location())
                            .append(" (").append(issue.count()).append(" reports)\n");
                }
            }
        }

        List<GeminiGateway.GeminiTurn> turns = new ArrayList<>();
        if (request.history() != null) {
            for (AssistantDtos.ConversationTurn turn : request.history()) {
                String normalizedRole = "assistant".equalsIgnoreCase(turn.role()) || "model".equalsIgnoreCase(turn.role())
                        ? "model"
                        : "user";
                turns.add(new GeminiGateway.GeminiTurn(normalizedRole, turn.text().trim()));
            }
        }
        turns.add(new GeminiGateway.GeminiTurn("user", request.question().trim()));

        GeminiGateway.GeminiResult result = geminiGateway.generateContent(context.toString(), turns);

        List<String> groundedSources = faqs.stream()
                .map(CampusFaq::getCategory)
                .distinct()
                .collect(Collectors.toCollection(ArrayList::new));
        groundedSources.add("Authorized Ticket Scope (" + principal.getRole().name() + ")");

        return new AssistantDtos.AskResponse(
                result.text(),
                result.model(),
                groundedSources,
                Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public AssistantDtos.InsightsBriefingResponse generateInsightsBriefing(UserPrincipal principal) {
        PlatformDtos.AnalyticsSummaryResponse analytics = analyticsService.getAnalyticsSummary(principal, false);

        String systemInstruction = """
                You are CampusPulse AI Analytics Advisor for university operations staff and administrators.
                Summarize the provided scoped metrics into exactly 3 concise bullet points:
                1. Workload & SLA health (mention exact counts and whether average resolution time is available or not yet recorded).
                2. Highest-volume categories or department bottlenecks.
                3. Recurring 90-day location issues and recommended preventive action.
                Only reference numbers and facts explicitly present in the provided metrics.
                """;

        StringBuilder prompt = new StringBuilder();
        prompt.append("Scoped Role: ").append(principal.getRole()).append("\n");
        prompt.append("Total tickets: ").append(analytics.totalTickets()).append("\n");
        prompt.append("Open tickets: ").append(analytics.openTickets()).append("\n");
        prompt.append("Resolved tickets: ").append(analytics.resolvedTickets()).append("\n");
        prompt.append("Overdue tickets: ").append(analytics.overdueTickets()).append("\n");
        prompt.append("Average resolution hours: ")
                .append(analytics.averageResolutionHours() != null ? analytics.averageResolutionHours() + "h" : "Not yet available (0 resolved tickets)")
                .append("\n");

        prompt.append("Category distribution:\n");
        if (analytics.categoryDistribution().isEmpty()) {
            prompt.append("- None recorded\n");
        } else {
            for (PlatformDtos.CategoryStatResponse stat : analytics.categoryDistribution()) {
                prompt.append("- ").append(stat.categoryName()).append(": ")
                        .append(stat.count()).append(" (").append(stat.percentage()).append("%)\n");
            }
        }

        prompt.append("Department performance:\n");
        for (PlatformDtos.DepartmentPerformanceResponse dept : analytics.departmentPerformance()) {
            prompt.append("- ").append(dept.departmentName())
                    .append(": total=").append(dept.totalTickets())
                    .append(", resolved=").append(dept.resolvedTickets())
                    .append(", overdue=").append(dept.overdueTickets())
                    .append(", avgHours=").append(dept.averageResolutionHours() != null ? dept.averageResolutionHours() : "N/A")
                    .append("\n");
        }

        prompt.append("Recurring 90-day patterns:\n");
        if (analytics.recurringIssues().isEmpty()) {
            prompt.append("- None detected\n");
        } else {
            for (PlatformDtos.RecurringIssueResponse issue : analytics.recurringIssues()) {
                prompt.append("- ").append(issue.categoryName()).append(" at ").append(issue.location())
                        .append(" (").append(issue.count()).append(" reports)\n");
            }
        }

        GeminiGateway.GeminiResult result = geminiGateway.generateContent(
                systemInstruction,
                List.of(new GeminiGateway.GeminiTurn("user", prompt.toString()))
        );

        return new AssistantDtos.InsightsBriefingResponse(
                result.text(),
                result.model(),
                Instant.now()
        );
    }
}
