package com.campuspulse.service;

import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.entity.AdminAuditLog;
import com.campuspulse.repository.AdminAuditLogRepository;
import com.campuspulse.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuditLogService {

    private final AdminAuditLogRepository auditLogRepository;

    public AuditLogService(AdminAuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(
            UserPrincipal actor,
            String action,
            String targetType,
            String targetId,
            String details
    ) {
        String actorEmail = actor != null ? actor.getEmail() : "system";
        String actorRole = actor != null && actor.getRole() != null ? actor.getRole().name() : "SYSTEM";
        auditLogRepository.save(new AdminAuditLog(
                actor != null ? actor.getId() : null,
                actorEmail,
                actorRole,
                action,
                targetType,
                targetId,
                details
        ));
    }

    @Transactional(readOnly = true)
    public PagedResponse<PlatformDtos.AuditLogResponse> listLogs(int page, int size, String action) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize);

        Page<AdminAuditLog> result = (action != null && !action.isBlank())
                ? auditLogRepository.findByActionIgnoreCaseOrderByCreatedAtDesc(action.trim(), pageable)
                : auditLogRepository.findAllByOrderByCreatedAtDesc(pageable);

        return PagedResponse.from(result.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public List<PlatformDtos.AuditLogResponse> listRecentLogs() {
        return auditLogRepository.findTop15ByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private PlatformDtos.AuditLogResponse toResponse(AdminAuditLog log) {
        return new PlatformDtos.AuditLogResponse(
                log.getId(),
                log.getActorId(),
                log.getActorEmail(),
                log.getActorRole(),
                log.getAction(),
                log.getTargetType(),
                log.getTargetId(),
                log.getDetails(),
                log.getCreatedAt()
        );
    }
}
