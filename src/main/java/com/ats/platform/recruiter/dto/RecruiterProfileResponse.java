package com.ats.platform.recruiter.dto;

import com.ats.platform.recruiter.entity.RecruiterProfile;
import java.util.UUID;

public record RecruiterProfileResponse(
        UUID id,
        String email,
        String fullName,
        String jobTitle,
        String phone,
        CompanyResponse company
) {
    public static RecruiterProfileResponse from(RecruiterProfile profile) {
        return new RecruiterProfileResponse(
                profile.getId(),
                profile.getUser().getEmail(),
                profile.getUser().getFullName(),
                profile.getJobTitle(),
                profile.getPhone(),
                profile.getCompany() != null ? CompanyResponse.from(profile.getCompany()) : null
        );
    }
}
