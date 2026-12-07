package com.campuspulse.controller;

import com.campuspulse.dto.CategoryDto;
import com.campuspulse.dto.DepartmentDto;
import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.dto.UserProfileResponse;
import com.campuspulse.security.UserPrincipal;
import com.campuspulse.service.AdminService;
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
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Administration", description = "User access management, departments, and category governance (Admin only)")
public class AdminController {

    private final AdminService adminService;
    private final ReferenceDataService referenceDataService;

    public AdminController(AdminService adminService, ReferenceDataService referenceDataService) {
        this.adminService = adminService;
        this.referenceDataService = referenceDataService;
    }

    @GetMapping("/users")
    @Operation(summary = "List all registered user accounts (paginated)")
    public ResponseEntity<PagedResponse<UserProfileResponse>> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(adminService.listUsers(page, size));
    }

    @PatchMapping("/users/{id}")
    @Operation(summary = "Update a user's role, department assignment, or active status")
    public ResponseEntity<UserProfileResponse> updateUserAccess(
            @PathVariable UUID id,
            @Valid @RequestBody PlatformDtos.UpdateUserAccessRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(adminService.updateUserAccess(id, request, principal));
    }

    @PostMapping("/departments")
    @Operation(summary = "Create a new campus department")
    public ResponseEntity<DepartmentDto> createDepartment(
            @Valid @RequestBody DepartmentDto.CreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(referenceDataService.createDepartment(request));
    }

    @PostMapping("/categories")
    @Operation(summary = "Create a new ticket category mapped to a department")
    public ResponseEntity<CategoryDto> createCategory(
            @Valid @RequestBody CategoryDto.CreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(referenceDataService.createCategory(request));
    }
}
