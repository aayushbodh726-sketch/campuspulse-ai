package com.campuspulse.controller;

import com.campuspulse.dto.AssistantDtos;
import com.campuspulse.security.UserPrincipal;
import com.campuspulse.service.AssistantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/assistant")
@Tag(name = "Campus Assistant", description = "Verified university FAQs and server-side Gemini AI guidance")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @GetMapping("/faqs")
    @Operation(summary = "List verified university FAQs used to ground the assistant")
    public ResponseEntity<List<AssistantDtos.FaqResponse>> listFaqs() {
        return ResponseEntity.ok(assistantService.listFaqs());
    }

    @PostMapping("/ask")
    @Operation(summary = "Ask the grounded CampusPulse AI assistant a question")
    public ResponseEntity<AssistantDtos.AskResponse> ask(
            @Valid @RequestBody AssistantDtos.AskRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(assistantService.ask(request, principal));
    }

    @PostMapping("/categorize")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    @Operation(summary = "AI-powered ticket categorization and priority recommendation (Staff and Admin)")
    public ResponseEntity<AssistantDtos.CategorizeTicketResponse> categorizeTicket(
            @Valid @RequestBody AssistantDtos.CategorizeTicketRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(assistantService.categorizeTicket(request));
    }
}
