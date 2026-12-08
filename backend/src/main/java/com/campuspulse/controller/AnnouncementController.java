package com.campuspulse.controller;

import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.security.UserPrincipal;
import com.campuspulse.service.AnnouncementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/announcements")
@Tag(name = "Announcements", description = "Campus-wide notices and administrative bulletins")
public class AnnouncementController {

    private final AnnouncementService announcementService;

    public AnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @GetMapping
    @Operation(summary = "List campus announcements ordered by publication date")
    public ResponseEntity<PagedResponse<PlatformDtos.AnnouncementResponse>> listAnnouncements(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(announcementService.listAnnouncements(page, size));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    @Operation(summary = "Publish a new campus announcement (Staff and Admin)")
    public ResponseEntity<PlatformDtos.AnnouncementResponse> createAnnouncement(
            @Valid @RequestBody PlatformDtos.CreateAnnouncementRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(announcementService.createAnnouncement(request, principal));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    @Operation(summary = "Delete a campus announcement (Staff and Admin)")
    public ResponseEntity<Void> deleteAnnouncement(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        announcementService.deleteAnnouncement(id, principal);
        return ResponseEntity.noContent().build();
    }
}
