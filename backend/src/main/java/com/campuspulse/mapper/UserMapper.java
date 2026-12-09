package com.campuspulse.mapper;

import com.campuspulse.dto.UserProfileResponse;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.Department;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserProfileResponse toProfileResponse(AppUser user) {
        Department department = user.getDepartment();
        return new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                department != null ? department.getId() : null,
                department != null ? department.getName() : null,
                user.isActive(),
                user.isEmailVerified(),
                user.getEmailVerifiedAt(),
                user.getCreatedAt()
        );
    }
}
