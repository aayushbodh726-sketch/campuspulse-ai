package com.campuspulse.controller;

import com.campuspulse.dto.CategoryDto;
import com.campuspulse.dto.DepartmentDto;
import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.dto.UserProfileResponse;
import com.campuspulse.entity.UserRole;
import com.campuspulse.security.UserPrincipal;
import com.campuspulse.service.AdminService;
import com.campuspulse.service.AuditLogService;
import com.campuspulse.service.ReferenceDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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

import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
@Tag(name = "Staff & Admin Portal", description = "Operational portal, user directory, department/category governance, and audit logs")
public class AdminController {

    private final AdminService adminService;
    private final ReferenceDataService referenceDataService;
    private final AuditLogService auditLogService;

    public AdminController(
            AdminService adminService,
            ReferenceDataService referenceDataService,
            AuditLogService auditLogService
    ) {
        this.adminService = adminService;
        this.referenceDataService = referenceDataService;
        this.auditLogService = auditLogService;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Get campus-wide Staff/Admin operational portal metrics and recent activity")
    public ResponseEntity<PlatformDtos.AdminDashboardResponse> getDashboard(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "false") boolean includeDemo
    ) {
        return ResponseEntity.ok(adminService.getDashboardSummary(principal, includeDemo));
    }

    @GetMapping("/users")
    @Operation(summary = "List registered user accounts and students (Staff and Admin)")
    public ResponseEntity<PagedResponse<UserProfileResponse>> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(adminService.listUsers(page, size, role, search));
    }

    @PostMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Provision a new staff, admin, or student user account (Admin only)")
    public ResponseEntity<UserProfileResponse> createUser(
            @Valid @RequestBody PlatformDtos.CreateUserRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminService.createUser(request, principal));
    }

    @PatchMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Promote, demote, assign department, or revoke access for a user (Admin only)")
    public ResponseEntity<UserProfileResponse> updateUserAccess(
            @PathVariable UUID id,
            @Valid @RequestBody PlatformDtos.UpdateUserAccessRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(adminService.updateUserAccess(id, request, principal));
    }

    @GetMapping("/audit-logs")
    @Operation(summary = "List persisted administrative and staff activity logs")
    public ResponseEntity<PagedResponse<PlatformDtos.AuditLogResponse>> listAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String action
    ) {
        return ResponseEntity.ok(auditLogService.listLogs(page, size, action));
    }

    @PostMapping("/departments")
    @Operation(summary = "Create a new campus department (Staff and Admin)")
    public ResponseEntity<DepartmentDto> createDepartment(
            @Valid @RequestBody DepartmentDto.CreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(referenceDataService.createDepartment(request, principal));
    }

    @PatchMapping("/departments/{id}")
    @Operation(summary = "Update an existing campus department (Staff and Admin)")
    public ResponseEntity<DepartmentDto> updateDepartment(
            @PathVariable UUID id,
            @Valid @RequestBody DepartmentDto.UpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(referenceDataService.updateDepartment(id, request, principal));
    }

    @PostMapping("/categories")
    @Operation(summary = "Create a new ticket category mapped to a department (Staff and Admin)")
    public ResponseEntity<CategoryDto> createCategory(
            @Valid @RequestBody CategoryDto.CreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(referenceDataService.createCategory(request, principal));
    }

    @PatchMapping("/categories/{id}")
    @Operation(summary = "Update an existing ticket category and department routing (Staff and Admin)")
    public ResponseEntity<CategoryDto> updateCategory(
            @PathVariable UUID id,
            @Valid @RequestBody CategoryDto.UpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(referenceDataService.updateCategory(id, request, principal));
    }
}
