package com.campuspulse.controller;

import com.campuspulse.dto.CategoryDto;
import com.campuspulse.dto.DepartmentDto;
import com.campuspulse.service.ReferenceDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Reference Data", description = "Campus departments and ticket category routing metadata")
public class ReferenceDataController {

    private final ReferenceDataService referenceDataService;

    public ReferenceDataController(ReferenceDataService referenceDataService) {
        this.referenceDataService = referenceDataService;
    }

    @GetMapping("/departments")
    @Operation(summary = "List all campus departments")
    public ResponseEntity<List<DepartmentDto>> listDepartments() {
        return ResponseEntity.ok(referenceDataService.listDepartments());
    }

    @GetMapping("/categories")
    @Operation(summary = "List all ticket categories with their assigned departments")
    public ResponseEntity<List<CategoryDto>> listCategories() {
        return ResponseEntity.ok(referenceDataService.listCategories());
    }
}
