package com.ats.platform.recruiter.dto;

import jakarta.validation.constraints.Size;

public record UpdateRecruiterProfileRequest(
        @Size(max = 255) String jobTitle,
        @Size(max = 30) String phone
) {
}
