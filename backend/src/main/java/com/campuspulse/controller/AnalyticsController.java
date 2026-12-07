package com.campuspulse.controller;

import com.campuspulse.dto.AssistantDtos;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.security.UserPrincipal;
import com.campuspulse.service.AnalyticsService;
import com.campuspulse.service.AssistantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
@Tag(name = "Analytics", description = "Real database metrics, SLA performance, and recurring campus issue detection")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final AssistantService assistantService;

    public AnalyticsController(AnalyticsService analyticsService, AssistantService assistantService) {
        this.analyticsService = analyticsService;
        this.assistantService = assistantService;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    @Operation(summary = "Get department-scoped (Staff) or campus-wide (Admin) analytics summary")
    public ResponseEntity<PlatformDtos.AnalyticsSummaryResponse> getSummary(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "false") boolean includeDemo
    ) {
        return ResponseEntity.ok(analyticsService.getAnalyticsSummary(principal, includeDemo));
    }

    @PostMapping("/ai-summary")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    @Operation(summary = "Generate an AI operational briefing grounded in scoped analytics metrics")
    public ResponseEntity<AssistantDtos.InsightsBriefingResponse> getAiBriefing(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(assistantService.generateInsightsBriefing(principal));
    }
}
