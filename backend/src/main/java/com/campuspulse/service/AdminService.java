package com.campuspulse.service;

import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.dto.UserProfileResponse;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.UserRole;
import com.campuspulse.exception.BusinessRuleException;
import com.campuspulse.exception.ResourceNotFoundException;
import com.campuspulse.mapper.UserMapper;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.DepartmentRepository;
import com.campuspulse.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AdminService {

    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final UserMapper userMapper;

    public AdminService(
            AppUserRepository userRepository,
            DepartmentRepository departmentRepository,
            UserMapper userMapper
    ) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public PagedResponse<UserProfileResponse> listUsers(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Page<AppUser> users = userRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(safePage, safeSize));
        return PagedResponse.from(users.map(userMapper::toProfileResponse));
    }

    @Transactional
    public UserProfileResponse updateUserAccess(
            UUID targetUserId,
            PlatformDtos.UpdateUserAccessRequest request,
            UserPrincipal adminPrincipal
    ) {
        AppUser target = userRepository.findByIdWithDepartment(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (targetUserId.equals(adminPrincipal.getId())) {
            if (request.role() != UserRole.ADMIN) {
                throw new BusinessRuleException("Administrators cannot demote their own account");
            }
            if (Boolean.FALSE.equals(request.active())) {
                throw new BusinessRuleException("Administrators cannot deactivate their own account");
            }
        }

        if (request.role() == UserRole.STAFF && request.departmentId() == null) {
            throw new BusinessRuleException("Staff accounts must be assigned to a department");
        }

        Department department = null;
        if (request.departmentId() != null) {
            department = departmentRepository.findById(request.departmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
        }

        target.setRole(request.role());
        target.setDepartment(department);
        if (request.active() != null) {
            target.setActive(request.active());
        }

        AppUser saved = userRepository.save(target);
        return userMapper.toProfileResponse(saved);
    }
}
