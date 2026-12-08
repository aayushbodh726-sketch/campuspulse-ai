package com.campuspulse.service;

import com.campuspulse.dto.CreateTicketRequest;
import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.dto.TicketActionDtos;
import com.campuspulse.dto.TicketResponse;
import com.campuspulse.dto.UserProfileResponse;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.CampusTicket;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.TicketCategory;
import com.campuspulse.entity.TicketHistory;
import com.campuspulse.entity.TicketPriority;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.entity.UserRole;
import com.campuspulse.exception.BusinessRuleException;
import com.campuspulse.exception.ResourceNotFoundException;
import com.campuspulse.mapper.TicketMapper;
import com.campuspulse.mapper.UserMapper;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.CampusTicketRepository;
import com.campuspulse.repository.TicketCategoryRepository;
import com.campuspulse.repository.TicketHistoryRepository;
import com.campuspulse.security.UserPrincipal;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class TicketService {

    private static final Set<TicketStatus> OPEN_STATUSES = EnumSet.of(
            TicketStatus.SUBMITTED,
            TicketStatus.ACKNOWLEDGED,
            TicketStatus.IN_PROGRESS,
            TicketStatus.REOPENED
    );

    private static final Set<TicketStatus> RESOLVED_STATUSES = EnumSet.of(
            TicketStatus.RESOLVED,
            TicketStatus.CLOSED
    );

    private static final Set<TicketStatus> TERMINAL_STATUSES = EnumSet.of(
            TicketStatus.RESOLVED,
            TicketStatus.CLOSED,
            TicketStatus.CANCELLED
    );

    private final CampusTicketRepository ticketRepository;
    private final TicketCategoryRepository categoryRepository;
    private final TicketHistoryRepository historyRepository;
    private final AppUserRepository userRepository;
    private final TicketPolicyService policyService;
    private final TicketNumberGenerator numberGenerator;
    private final NotificationService notificationService;
    private final TicketMapper ticketMapper;
    private final UserMapper userMapper;

    public TicketService(
            CampusTicketRepository ticketRepository,
            TicketCategoryRepository categoryRepository,
            TicketHistoryRepository historyRepository,
            AppUserRepository userRepository,
            TicketPolicyService policyService,
            TicketNumberGenerator numberGenerator,
            NotificationService notificationService,
            TicketMapper ticketMapper,
            UserMapper userMapper
    ) {
        this.ticketRepository = ticketRepository;
        this.categoryRepository = categoryRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
        this.policyService = policyService;
        this.numberGenerator = numberGenerator;
        this.notificationService = notificationService;
        this.ticketMapper = ticketMapper;
        this.userMapper = userMapper;
    }

    @Transactional
    public TicketResponse createTicket(CreateTicketRequest request, UserPrincipal principal) {
        AppUser requester = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated requester not found"));

        if (!requester.isEmailVerified()) {
            throw new BusinessRuleException(
                    "Please verify your email address before submitting a campus report. Check your inbox for the verification link."
            );
        }

        TicketCategory category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Ticket category not found"));

        Department department = category.getDepartment();
        TicketPriority priority = policyService.suggestPriority(
                category.getSlug(),
                request.impact(),
                request.urgency()
        );
        Instant now = Instant.now();
        Instant deadline = policyService.calculateDeadline(priority, now);

        CampusTicket ticket = new CampusTicket();
        ticket.setTicketNumber(numberGenerator.nextTicketNumber());
        ticket.setRequester(requester);
        ticket.setCategory(category);
        ticket.setDepartment(department);
        ticket.setTitle(request.title().trim());
        ticket.setDescription(request.description().trim());
        ticket.setLocation(request.location().trim());
        ticket.setImpact(request.impact());
        ticket.setUrgency(request.urgency());
        ticket.setPriority(priority);
        ticket.setStatus(TicketStatus.SUBMITTED);
        ticket.setDemo(false);
        ticket.setResolutionDeadline(deadline);

        CampusTicket saved = ticketRepository.save(ticket);

        TicketHistory initialHistory = historyRepository.save(new TicketHistory(
                saved,
                requester,
                null,
                TicketStatus.SUBMITTED,
                "Issue submitted and auto-routed to " + department.getName() + "."
        ));

        notificationService.notifyDepartmentStaff(
                department.getId(),
                "New " + priority.name() + " ticket " + saved.getTicketNumber(),
                saved.getTitle() + " reported at " + saved.getLocation() + "."
        );

        return ticketMapper.toDetailResponse(saved, List.of(initialHistory));
    }

    @Transactional(readOnly = true)
    public PagedResponse<TicketResponse> listTickets(
            UserPrincipal principal,
            TicketStatus status,
            TicketPriority priority,
            UUID categoryId,
            UUID departmentId,
            String search,
            boolean includeDemo,
            int page,
            int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);

        Specification<CampusTicket> spec = buildScopedSpecification(
                principal, status, priority, categoryId, departmentId, search, includeDemo
        );

        Page<CampusTicket> result = ticketRepository.findAll(
                spec,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"))
        );

        return PagedResponse.from(result.map(ticketMapper::toSummaryResponse));
    }

    @Transactional(readOnly = true)
    public PlatformDtos.TicketPersonalSummaryResponse getPersonalSummary(
            UserPrincipal principal,
            boolean includeDemo
    ) {
        Specification<CampusTicket> baseSpec = buildScopedSpecification(
                principal, null, null, null, null, null, includeDemo
        );
        List<CampusTicket> visibleTickets = ticketRepository.findAll(baseSpec);

        Instant now = Instant.now();
        long total = visibleTickets.size();
        long open = visibleTickets.stream()
                .filter(t -> OPEN_STATUSES.contains(t.getStatus()))
                .count();
        long resolved = visibleTickets.stream()
                .filter(t -> RESOLVED_STATUSES.contains(t.getStatus()))
                .count();
        long overdue = visibleTickets.stream()
                .filter(t -> !TERMINAL_STATUSES.contains(t.getStatus())
                        && t.getResolutionDeadline() != null
                        && t.getResolutionDeadline().isBefore(now))
                .count();

        return new PlatformDtos.TicketPersonalSummaryResponse(total, open, resolved, overdue);
    }

    @Transactional(readOnly = true)
    public TicketResponse getTicket(UUID ticketId, UserPrincipal principal) {
        CampusTicket ticket = ticketRepository.findWithDetailsById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found"));

        verifyTicketAccess(ticket, principal);
        List<TicketHistory> history = historyRepository.findByTicketIdWithActorOrderByCreatedAtAsc(ticketId);
        return ticketMapper.toDetailResponse(ticket, history);
    }

    @Transactional
    public TicketResponse updateStatus(
            UUID ticketId,
            TicketActionDtos.UpdateStatusRequest request,
            UserPrincipal principal
    ) {
        CampusTicket ticket = ticketRepository.findWithDetailsById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found"));

        verifyTicketAccess(ticket, principal);

        AppUser actor = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        TicketStatus current = ticket.getStatus();
        TicketStatus next = request.status();

        if (current == next) {
            throw new BusinessRuleException("Ticket is already in status " + next);
        }
        if (!policyService.canTransition(current, next)) {
            throw new BusinessRuleException("Invalid status transition from " + current + " to " + next);
        }
        if (!policyService.isRolePermittedForTransition(principal.getRole(), current, next)) {
            throw new AccessDeniedException(
                    "Role " + principal.getRole() + " is not permitted to transition ticket from "
                            + current + " to " + next
            );
        }

        ticket.setStatus(next);
        if (RESOLVED_STATUSES.contains(next)) {
            if (ticket.getResolvedAt() == null) {
                ticket.setResolvedAt(Instant.now());
            }
        } else if (next == TicketStatus.REOPENED) {
            ticket.setResolvedAt(null);
        }

        CampusTicket saved = ticketRepository.save(ticket);

        String note = request.note() != null && !request.note().trim().isEmpty()
                ? request.note().trim()
                : "Status updated from " + current + " to " + next + ".";

        historyRepository.save(new TicketHistory(saved, actor, current, next, note));

        if (!saved.getRequester().getId().equals(actor.getId())) {
            notificationService.notifyUser(
                    saved.getRequester(),
                    "Ticket " + saved.getTicketNumber() + " updated",
                    "Status changed to " + next + "."
            );
        } else if (saved.getAssignedStaff() != null && !saved.getAssignedStaff().getId().equals(actor.getId())) {
            notificationService.notifyUser(
                    saved.getAssignedStaff(),
                    "Ticket " + saved.getTicketNumber() + " updated by requester",
                    "Requester changed ticket status to " + next + "."
            );
        }

        List<TicketHistory> history = historyRepository.findByTicketIdWithActorOrderByCreatedAtAsc(ticketId);
        return ticketMapper.toDetailResponse(saved, history);
    }

    @Transactional
    public TicketResponse assignStaff(
            UUID ticketId,
            TicketActionDtos.AssignStaffRequest request,
            UserPrincipal principal
    ) {
        CampusTicket ticket = ticketRepository.findWithDetailsById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found"));

        if (principal.getRole() == UserRole.STUDENT) {
            throw new AccessDeniedException("Students cannot assign staff to tickets");
        }
        if (principal.getRole() == UserRole.STAFF) {
            if (principal.getDepartmentId() == null
                    || !principal.getDepartmentId().equals(ticket.getDepartment().getId())) {
                throw new AccessDeniedException("You can only assign tickets within your own department");
            }
        }

        AppUser actor = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        AppUser assignee = userRepository.findByIdWithDepartment(request.staffId())
                .orElseThrow(() -> new ResourceNotFoundException("Assignee user not found"));

        if (!assignee.isActive()) {
            throw new BusinessRuleException("Cannot assign a deactivated user");
        }
        if (assignee.getRole() == UserRole.STUDENT) {
            throw new BusinessRuleException("Tickets can only be assigned to staff or administrators");
        }
        if (assignee.getRole() == UserRole.STAFF
                && (assignee.getDepartment() == null
                || !assignee.getDepartment().getId().equals(ticket.getDepartment().getId()))) {
            throw new BusinessRuleException("Assigned staff member must belong to " + ticket.getDepartment().getName());
        }

        TicketStatus previousStatus = ticket.getStatus();
        TicketStatus nextStatus = previousStatus == TicketStatus.SUBMITTED
                ? TicketStatus.ACKNOWLEDGED
                : previousStatus;

        ticket.setAssignedStaff(assignee);
        ticket.setStatus(nextStatus);
        CampusTicket saved = ticketRepository.save(ticket);

        String note = request.note() != null && !request.note().trim().isEmpty()
                ? request.note().trim()
                : "Assigned to " + assignee.getFullName() + ".";

        historyRepository.save(new TicketHistory(saved, actor, previousStatus, nextStatus, note));

        if (!assignee.getId().equals(actor.getId())) {
            notificationService.notifyUser(
                    assignee,
                    "Assigned ticket " + saved.getTicketNumber(),
                    saved.getTitle() + " (" + saved.getLocation() + ") has been assigned to you."
            );
        }
        if (!saved.getRequester().getId().equals(actor.getId())) {
            notificationService.notifyUser(
                    saved.getRequester(),
                    "Staff assigned to " + saved.getTicketNumber(),
                    assignee.getFullName() + " is now handling your request."
            );
        }

        List<TicketHistory> history = historyRepository.findByTicketIdWithActorOrderByCreatedAtAsc(ticketId);
        return ticketMapper.toDetailResponse(saved, history);
    }

    @Transactional
    public TicketResponse addComment(
            UUID ticketId,
            TicketActionDtos.AddCommentRequest request,
            UserPrincipal principal
    ) {
        CampusTicket ticket = ticketRepository.findWithDetailsById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found"));

        verifyTicketAccess(ticket, principal);

        if (ticket.getStatus() == TicketStatus.CANCELLED) {
            throw new BusinessRuleException("Comments cannot be added to cancelled tickets");
        }

        AppUser actor = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        historyRepository.save(new TicketHistory(
                ticket,
                actor,
                ticket.getStatus(),
                ticket.getStatus(),
                request.note().trim()
        ));

        if (!ticket.getRequester().getId().equals(actor.getId())) {
            notificationService.notifyUser(
                    ticket.getRequester(),
                    "New update on " + ticket.getTicketNumber(),
                    actor.getFullName() + " added a comment on your ticket."
            );
        } else if (ticket.getAssignedStaff() != null && !ticket.getAssignedStaff().getId().equals(actor.getId())) {
            notificationService.notifyUser(
                    ticket.getAssignedStaff(),
                    "Student reply on " + ticket.getTicketNumber(),
                    actor.getFullName() + " posted a follow-up comment."
            );
        }

        List<TicketHistory> history = historyRepository.findByTicketIdWithActorOrderByCreatedAtAsc(ticketId);
        return ticketMapper.toDetailResponse(ticket, history);
    }

    @Transactional(readOnly = true)
    public List<UserProfileResponse> listAssignableStaff(UserPrincipal principal, UUID departmentId) {
        if (principal.getRole() == UserRole.STUDENT) {
            throw new AccessDeniedException("Students cannot list assignable staff members");
        }
        if (principal.getRole() == UserRole.STAFF) {
            if (principal.getDepartmentId() == null) {
                return List.of();
            }
            return userRepository.findByDepartmentIdAndRoleAndActiveTrue(
                            principal.getDepartmentId(),
                            UserRole.STAFF
                    )
                    .stream()
                    .map(userMapper::toProfileResponse)
                    .toList();
        }
        if (departmentId != null) {
            return userRepository.findByDepartmentIdAndRoleAndActiveTrue(departmentId, UserRole.STAFF)
                    .stream()
                    .map(userMapper::toProfileResponse)
                    .toList();
        }
        List<AppUser> staffAndAdmins = new ArrayList<>();
        staffAndAdmins.addAll(userRepository.findByRole(UserRole.STAFF));
        staffAndAdmins.addAll(userRepository.findByRole(UserRole.ADMIN));
        return staffAndAdmins.stream()
                .filter(AppUser::isActive)
                .map(userMapper::toProfileResponse)
                .toList();
    }

    private void verifyTicketAccess(CampusTicket ticket, UserPrincipal principal) {
        if (principal.getRole() == UserRole.ADMIN) {
            return;
        }
        if (principal.getRole() == UserRole.STUDENT) {
            if (!ticket.getRequester().getId().equals(principal.getId())) {
                throw new AccessDeniedException("Students can only access their own tickets");
            }
            return;
        }
        if (principal.getRole() == UserRole.STAFF) {
            boolean matchesDepartment = principal.getDepartmentId() != null
                    && ticket.getDepartment().getId().equals(principal.getDepartmentId());
            boolean isAssigned = ticket.getAssignedStaff() != null
                    && ticket.getAssignedStaff().getId().equals(principal.getId());
            if (!matchesDepartment && !isAssigned) {
                throw new AccessDeniedException("Staff can only access tickets in their assigned department");
            }
            return;
        }
        throw new AccessDeniedException("Access denied");
    }

    private Specification<CampusTicket> buildScopedSpecification(
            UserPrincipal principal,
            TicketStatus status,
            TicketPriority priority,
            UUID categoryId,
            UUID departmentId,
            String search,
            boolean includeDemo
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (principal.getRole() == UserRole.STUDENT) {
                predicates.add(cb.equal(root.get("requester").get("id"), principal.getId()));
            } else if (principal.getRole() == UserRole.STAFF) {
                if (principal.getDepartmentId() != null) {
                    predicates.add(cb.or(
                            cb.equal(root.get("department").get("id"), principal.getDepartmentId()),
                            cb.equal(root.get("assignedStaff").get("id"), principal.getId())
                    ));
                } else {
                    predicates.add(cb.equal(root.get("assignedStaff").get("id"), principal.getId()));
                }
            }

            if (!includeDemo) {
                predicates.add(cb.isFalse(root.get("demo")));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (departmentId != null && principal.getRole() == UserRole.ADMIN) {
                predicates.add(cb.equal(root.get("department").get("id"), departmentId));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("ticketNumber")), pattern),
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("location")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)
                ));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
