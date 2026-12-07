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
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class ReferenceDataService {

    private final DepartmentRepository departmentRepository;
    private final TicketCategoryRepository categoryRepository;
    private final PlatformMapper platformMapper;

    public ReferenceDataService(
            DepartmentRepository departmentRepository,
            TicketCategoryRepository categoryRepository,
            PlatformMapper platformMapper
    ) {
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
        this.platformMapper = platformMapper;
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
    public DepartmentDto createDepartment(DepartmentDto.CreateRequest request) {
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
        return platformMapper.toDepartmentDto(saved);
    }

    @Transactional
    public CategoryDto createCategory(CategoryDto.CreateRequest request) {
        String name = request.name().trim();
        String slug = normalizeSlug(request.slug());

        if (categoryRepository.existsBySlug(slug)) {
            throw new ConflictException("A category with this slug already exists");
        }

        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        TicketCategory saved = categoryRepository.save(new TicketCategory(name, slug, department));
        return platformMapper.toCategoryDto(saved);
    }

    private String normalizeSlug(String rawSlug) {
        return rawSlug.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9-]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
