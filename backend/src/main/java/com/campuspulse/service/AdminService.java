package com.campuspulse.service;

import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.dto.TicketResponse;
import com.campuspulse.dto.UserProfileResponse;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.CampusTicket;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.TicketPriority;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.entity.UserRole;
import com.campuspulse.exception.BusinessRuleException;
import com.campuspulse.exception.ConflictException;
import com.campuspulse.exception.ResourceNotFoundException;
import com.campuspulse.mapper.TicketMapper;
import com.campuspulse.mapper.UserMapper;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.CampusTicketRepository;
import com.campuspulse.repository.DepartmentRepository;
import com.campuspulse.security.UserPrincipal;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class AdminService {

    private static final Set<TicketStatus> PENDING_STATUSES = EnumSet.of(
            TicketStatus.SUBMITTED,
            TicketStatus.ACKNOWLEDGED,
            TicketStatus.REOPENED
    );

    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final CampusTicketRepository ticketRepository;
    private final AnalyticsService analyticsService;
    private final AuditLogService auditLogService;
    private final TicketMapper ticketMapper;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public AdminService(
            AppUserRepository userRepository,
            DepartmentRepository departmentRepository,
            CampusTicketRepository ticketRepository,
            AnalyticsService analyticsService,
            AuditLogService auditLogService,
            TicketMapper ticketMapper,
            UserMapper userMapper,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.ticketRepository = ticketRepository;
        this.analyticsService = analyticsService;
        this.auditLogService = auditLogService;
        this.ticketMapper = ticketMapper;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public PlatformDtos.AdminDashboardResponse getDashboardSummary(UserPrincipal principal, boolean includeDemo) {
        PlatformDtos.AnalyticsSummaryResponse analytics = analyticsService.getAnalyticsSummary(principal, includeDemo);

        List<CampusTicket> scopedTickets = ticketRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .filter(ticket -> includeDemo || !ticket.isDemo())
                .toList();

        long pendingTickets = scopedTickets.stream()
                .filter(t -> PENDING_STATUSES.contains(t.getStatus()))
                .count();
        long inProgressTickets = scopedTickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.IN_PROGRESS)
                .count();
        long criticalTickets = scopedTickets.stream()
                .filter(t -> t.getStatus() != TicketStatus.CANCELLED && t.getPriority() == TicketPriority.CRITICAL)
                .count();
        long highTickets = scopedTickets.stream()
                .filter(t -> t.getStatus() != TicketStatus.CANCELLED && t.getPriority() == TicketPriority.HIGH)
                .count();

        List<TicketResponse> recentTickets = scopedTickets.stream()
                .limit(8)
                .map(ticketMapper::toSummaryResponse)
                .toList();

        return new PlatformDtos.AdminDashboardResponse(
                userRepository.count(),
                userRepository.countByRole(UserRole.STUDENT),
                userRepository.countByRole(UserRole.STAFF),
                userRepository.countByRole(UserRole.ADMIN),
                userRepository.countByActiveTrue(),
                userRepository.countByEmailVerifiedTrue(),
                analytics.totalTickets(),
                analytics.openTickets(),
                pendingTickets,
                inProgressTickets,
                analytics.resolvedTickets(),
                criticalTickets,
                highTickets,
                criticalTickets + highTickets,
                analytics.overdueTickets(),
                analytics,
                recentTickets,
                auditLogService.listRecentLogs()
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<UserProfileResponse> listUsers(int page, int size, UserRole role, String search) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);

        Specification<AppUser> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<AppUser> users = userRepository.findAll(
                spec,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        return PagedResponse.from(users.map(userMapper::toProfileResponse));
    }

    @Transactional
    public UserProfileResponse createUser(
            PlatformDtos.CreateUserRequest request,
            UserPrincipal adminPrincipal
    ) {
        requireAdminAuthority(adminPrincipal);

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email address already exists");
        }

        Department department = null;
        if (request.departmentId() != null) {
            department = departmentRepository.findById(request.departmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
        }

        AppUser user = new AppUser(
                request.fullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.role(),
                department
        );
        user.markEmailVerified(Instant.now());

        AppUser saved = userRepository.save(user);

        auditLogService.record(
                adminPrincipal,
                "CREATE_USER",
                "USER",
                saved.getId().toString(),
                "Provisioned " + saved.getRole() + " account for " + saved.getEmail()
                        + (department != null ? " (Dept: " + department.getName() + ")" : "")
        );

        return userMapper.toProfileResponse(saved);
    }

    @Transactional
    public UserProfileResponse updateUserAccess(
            UUID targetUserId,
            PlatformDtos.UpdateUserAccessRequest request,
            UserPrincipal adminPrincipal
    ) {
        requireAdminAuthority(adminPrincipal);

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

        Department department = null;
        if (request.departmentId() != null) {
            department = departmentRepository.findById(request.departmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
        }

        UserRole previousRole = target.getRole();
        boolean previousActive = target.isActive();
        UUID previousDepartmentId = target.getDepartment() != null ? target.getDepartment().getId() : null;

        target.setRole(request.role());
        target.setDepartment(department);
        boolean nextActive = request.active() != null ? request.active() : target.isActive();
        target.setActive(nextActive);

        boolean roleChanged = previousRole != request.role();
        boolean activeChanged = previousActive != nextActive;
        boolean deptChanged = !Objects.equals(previousDepartmentId, request.departmentId());

        // Immediately invalidate active JWTs when role or account activation status changes
        if (roleChanged || activeChanged) {
            target.incrementTokenVersion();
        }

        AppUser saved = userRepository.save(target);

        boolean staffAccessRevoked = (previousRole == UserRole.STAFF && request.role() == UserRole.STUDENT)
                || (previousActive && !nextActive && (previousRole == UserRole.STAFF || previousRole == UserRole.ADMIN));

        String actionName = staffAccessRevoked ? "REVOKE_STAFF_ACCESS" : "UPDATE_USER_ACCESS";
        StringBuilder details = new StringBuilder();
        details.append("Updated ").append(saved.getEmail())
                .append(": role ").append(previousRole).append(" -> ").append(request.role())
                .append(", active ").append(previousActive).append(" -> ").append(nextActive);
        if (deptChanged) {
            details.append(", department -> ").append(department != null ? department.getName() : "None");
        }

        auditLogService.record(
                adminPrincipal,
                actionName,
                "USER",
                saved.getId().toString(),
                details.toString()
        );

        return userMapper.toProfileResponse(saved);
    }

    private void requireAdminAuthority(UserPrincipal principal) {
        if (principal == null || principal.getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException(
                    "Only authorized ADMIN accounts can create staff accounts or modify user roles and access."
            );
        }
    }
}
