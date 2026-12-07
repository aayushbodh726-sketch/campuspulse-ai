package com.campuspulse.service;

import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.Notification;
import com.campuspulse.entity.UserRole;
import com.campuspulse.exception.ResourceNotFoundException;
import com.campuspulse.mapper.PlatformMapper;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AppUserRepository userRepository;
    private final PlatformMapper platformMapper;

    public NotificationService(
            NotificationRepository notificationRepository,
            AppUserRepository userRepository,
            PlatformMapper platformMapper
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.platformMapper = platformMapper;
    }

    @Transactional
    public void notifyUser(AppUser user, String title, String message) {
        if (user == null) {
            return;
        }
        notificationRepository.save(new Notification(user, title, message));
    }

    @Transactional
    public void notifyDepartmentStaff(UUID departmentId, String title, String message) {
        if (departmentId == null) {
            return;
        }
        List<AppUser> staffMembers = userRepository.findByDepartmentIdAndRoleAndActiveTrue(departmentId, UserRole.STAFF);
        if (staffMembers.isEmpty()) {
            return;
        }
        List<Notification> batch = staffMembers.stream()
                .map(staff -> new Notification(staff, title, message))
                .toList();
        notificationRepository.saveAll(batch);
    }

    @Transactional(readOnly = true)
    public PlatformDtos.NotificationInboxResponse getInbox(UUID userId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);

        Page<Notification> result = notificationRepository.findByUserIdOrderByCreatedAtDesc(
                userId,
                PageRequest.of(safePage, safeSize)
        );
        PagedResponse<PlatformDtos.NotificationResponse> paged = PagedResponse.from(
                result.map(platformMapper::toNotificationResponse)
        );
        long unreadCount = notificationRepository.countByUserIdAndReadFalse(userId);
        return new PlatformDtos.NotificationInboxResponse(paged, unreadCount);
    }

    @Transactional
    public PlatformDtos.NotificationResponse markRead(UUID notificationId, UUID userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));

        if (!notification.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You do not have permission to update this notification");
        }

        if (!notification.isRead()) {
            notification.setRead(true);
            notification = notificationRepository.save(notification);
        }
        return platformMapper.toNotificationResponse(notification);
    }

    @Transactional
    public void markAllRead(UUID userId) {
        List<Notification> unread = notificationRepository.findByUserIdAndReadFalse(userId);
        if (unread.isEmpty()) {
            return;
        }
        unread.forEach(item -> item.setRead(true));
        notificationRepository.saveAll(unread);
    }
}
