package com.campuspulse.controller;

import com.campuspulse.dto.CreateTicketRequest;
import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.dto.TicketActionDtos;
import com.campuspulse.dto.TicketResponse;
import com.campuspulse.dto.UserProfileResponse;
import com.campuspulse.entity.TicketPriority;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.security.UserPrincipal;
import com.campuspulse.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tickets")
@Tag(name = "Tickets", description = "Campus issue reporting, routing, assignment, triage, comments, and export")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping
    @Operation(summary = "Create a new campus ticket (auto-routed and prioritized)")
    public ResponseEntity<TicketResponse> createTicket(
            @Valid @RequestBody CreateTicketRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ticketService.createTicket(request, principal));
    }

    @GetMapping
    @Operation(summary = "List tickets scoped to the authenticated user's role with filtering and pagination")
    public ResponseEntity<PagedResponse<TicketResponse>> listTickets(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketPriority priority,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean includeDemo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ticketService.listTickets(
                principal, status, priority, categoryId, departmentId, search, includeDemo, page, size
        ));
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    @Operation(summary = "Export filtered campus tickets as a CSV file (Staff and Admin)")
    public ResponseEntity<byte[]> exportTicketsCsv(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketPriority priority,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean includeDemo
    ) {
        String csv = ticketService.exportTicketsCsv(
                principal, status, priority, categoryId, departmentId, search, includeDemo
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"campuspulse-tickets.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/summary")
    @Operation(summary = "Get personal or campus-scoped ticket summary counts")
    public ResponseEntity<PlatformDtos.TicketPersonalSummaryResponse> getSummary(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "false") boolean includeDemo
    ) {
        return ResponseEntity.ok(ticketService.getPersonalSummary(principal, includeDemo));
    }

    @GetMapping("/assignable-staff")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    @Operation(summary = "List active staff and administrator accounts available for ticket assignment")
    public ResponseEntity<List<UserProfileResponse>> listAssignableStaff(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) UUID departmentId
    ) {
        return ResponseEntity.ok(ticketService.listAssignableStaff(principal, departmentId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get ticket details and complete audit history")
    public ResponseEntity<TicketResponse> getTicket(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ticketService.getTicket(id, principal));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Transition ticket status according to role permissions")
    public ResponseEntity<TicketResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody TicketActionDtos.UpdateStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ticketService.updateStatus(id, request, principal));
    }

    @PatchMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    @Operation(summary = "Assign ticket to an active staff member or administrator")
    public ResponseEntity<TicketResponse> assignStaff(
            @PathVariable UUID id,
            @Valid @RequestBody TicketActionDtos.AssignStaffRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ticketService.assignStaff(id, request, principal));
    }

    @PatchMapping("/{id}/triage")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    @Operation(summary = "Update ticket priority, department, or category (Staff and Admin)")
    public ResponseEntity<TicketResponse> triageTicket(
            @PathVariable UUID id,
            @Valid @RequestBody TicketActionDtos.TriageTicketRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ticketService.triageTicket(id, request, principal));
    }

    @PostMapping("/{id}/comments")
    @Operation(summary = "Add a comment to a ticket's audit timeline")
    public ResponseEntity<TicketResponse> addComment(
            @PathVariable UUID id,
            @Valid @RequestBody TicketActionDtos.AddCommentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ticketService.addComment(id, request, principal));
    }
}
