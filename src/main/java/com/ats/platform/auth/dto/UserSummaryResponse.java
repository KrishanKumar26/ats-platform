package com.ats.platform.auth.dto;

import com.ats.platform.user.entity.RoleName;
import com.ats.platform.user.entity.User;
import java.util.UUID;

public record UserSummaryResponse(UUID id, String email, String fullName, RoleName role) {

    public static UserSummaryResponse from(User user) {
        return new UserSummaryResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
    }
}
