package com.campuspulse.service;

import com.campuspulse.dto.CategoryDto;
import com.campuspulse.dto.DepartmentDto;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.TicketCategory;
import com.campuspulse.exception.ConflictException;
import com.campuspulse.exception.ResourceNotFoundException;
import com.campuspulse.mapper.PlatformMapper;
import com.campuspulse.repository.DepartmentRepository;
import com.campuspulse.repository.TicketCategoryRepository;
import com.campuspulse.security.UserPrincipal;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ReferenceDataService {

    private final DepartmentRepository departmentRepository;
    private final TicketCategoryRepository categoryRepository;
    private final PlatformMapper platformMapper;
    private final AuditLogService auditLogService;

    public ReferenceDataService(
            DepartmentRepository departmentRepository,
            TicketCategoryRepository categoryRepository,
            PlatformMapper platformMapper,
            AuditLogService auditLogService
    ) {
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
        this.platformMapper = platformMapper;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<DepartmentDto> listDepartments() {
        return departmentRepository.findAll(Sort.by(Sort.Direction.ASC, "name"))
                .stream()
                .map(platformMapper::toDepartmentDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> listCategories() {
        return categoryRepository.findAllWithDepartment()
                .stream()
                .map(platformMapper::toCategoryDto)
                .toList();
    }

    @Transactional
    public DepartmentDto createDepartment(DepartmentDto.CreateRequest request, UserPrincipal actor) {
        String name = request.name().trim();
        String slug = normalizeSlug(request.slug());
        String description = request.description() != null ? request.description().trim() : null;

        if (departmentRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A department with this name already exists");
        }
        if (departmentRepository.existsBySlug(slug)) {
            throw new ConflictException("A department with this slug already exists");
        }

        Department saved = departmentRepository.save(new Department(name, slug, description));
        auditLogService.record(
                actor,
                "CREATE_DEPARTMENT",
                "DEPARTMENT",
                saved.getId().toString(),
                "Created department '" + saved.getName() + "' (" + saved.getSlug() + ")"
        );
        return platformMapper.toDepartmentDto(saved);
    }

    @Transactional
    public DepartmentDto updateDepartment(UUID id, DepartmentDto.UpdateRequest request, UserPrincipal actor) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        String name = request.name().trim();
        departmentRepository.findByNameIgnoreCase(name)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConflictException("A department with this name already exists");
                });

        department.setName(name);
        department.setDescription(request.description() != null ? request.description().trim() : null);

        Department saved = departmentRepository.save(department);
        auditLogService.record(
                actor,
                "UPDATE_DEPARTMENT",
                "DEPARTMENT",
                saved.getId().toString(),
                "Updated department '" + saved.getName() + "'"
        );
        return platformMapper.toDepartmentDto(saved);
    }

    @Transactional
    public CategoryDto createCategory(CategoryDto.CreateRequest request, UserPrincipal actor) {
        String name = request.name().trim();
        String slug = normalizeSlug(request.slug());

        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A category with this name already exists");
        }
        if (categoryRepository.existsBySlug(slug)) {
            throw new ConflictException("A category with this slug already exists");
        }

        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        TicketCategory saved = categoryRepository.save(new TicketCategory(name, slug, department));
        auditLogService.record(
                actor,
                "CREATE_CATEGORY",
                "CATEGORY",
                saved.getId().toString(),
                "Created category '" + saved.getName() + "' mapped to " + department.getName()
        );
        return platformMapper.toCategoryDto(saved);
    }

    @Transactional
    public CategoryDto updateCategory(UUID id, CategoryDto.UpdateRequest request, UserPrincipal actor) {
        TicketCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket category not found"));

        String name = request.name().trim();
        categoryRepository.findByNameIgnoreCase(name)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConflictException("A category with this name already exists");
                });

        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        category.setName(name);
        category.setDepartment(department);

        TicketCategory saved = categoryRepository.save(category);
        auditLogService.record(
                actor,
                "UPDATE_CATEGORY",
                "CATEGORY",
                saved.getId().toString(),
                "Updated category '" + saved.getName() + "' -> department " + department.getName()
        );
        return platformMapper.toCategoryDto(saved);
    }

    private String normalizeSlug(String rawSlug) {
        return rawSlug.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9-]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
