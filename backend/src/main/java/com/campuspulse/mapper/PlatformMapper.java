package com.campuspulse.mapper;

import com.campuspulse.dto.CategoryDto;
import com.campuspulse.dto.DepartmentDto;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.entity.Announcement;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.Notification;
import com.campuspulse.entity.TicketCategory;
import org.springframework.stereotype.Component;

@Component
public class PlatformMapper {

    public DepartmentDto toDepartmentDto(Department department) {
        return new DepartmentDto(
                department.getId(),
                department.getName(),
                department.getSlug(),
                department.getDescription(),
                department.getCreatedAt()
        );
    }

    public CategoryDto toCategoryDto(TicketCategory category) {
        return new CategoryDto(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getDepartment().getId(),
                category.getDepartment().getName()
        );
    }

    public PlatformDtos.AnnouncementResponse toAnnouncementResponse(Announcement announcement) {
        return new PlatformDtos.AnnouncementResponse(
                announcement.getId(),
                announcement.getTitle(),
                announcement.getContent(),
                announcement.getCategory(),
                announcement.getAuthor() != null ? announcement.getAuthor().getId() : null,
                announcement.getAuthor() != null ? announcement.getAuthor().getFullName() : "Campus Administration",
                announcement.getPublishedAt(),
                announcement.getCreatedAt()
        );
    }

    public PlatformDtos.NotificationResponse toNotificationResponse(Notification notification) {
        return new PlatformDtos.NotificationResponse(
                notification.getId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }
}
