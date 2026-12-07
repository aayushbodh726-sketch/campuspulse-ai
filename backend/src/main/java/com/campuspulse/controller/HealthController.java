package com.campuspulse.controller;

import com.campuspulse.dto.HealthResponse;
import com.campuspulse.service.HealthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
@Tag(name = "Health", description = "Service and database health status endpoints")
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping
    @Operation(summary = "Check API and PostgreSQL database connectivity")
    public ResponseEntity<HealthResponse> getHealth() {
        return ResponseEntity.ok(healthService.checkHealth());
    }
}
