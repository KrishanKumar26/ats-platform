package com.ats.platform.admin.dto;

import com.ats.platform.user.entity.RoleName;
import com.ats.platform.user.entity.User;
import com.ats.platform.user.entity.UserStatus;
import java.time.Instant;
import java.util.UUID;

public record AdminUserResponse(
        UUID id,
        String email,
        String fullName,
        RoleName role,
        UserStatus status,
        boolean emailVerified,
        Instant createdAt
) {
    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(
                user.getId(), user.getEmail(), user.getFullName(), user.getRole(),
                user.getStatus(), user.isEmailVerified(), user.getCreatedAt());
    }
}
