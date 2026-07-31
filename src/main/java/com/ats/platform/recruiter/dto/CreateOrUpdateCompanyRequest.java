package com.ats.platform.recruiter.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateOrUpdateCompanyRequest(
        @NotBlank @Size(max = 255) String name,
        @Size(max = 255) String website,
        @Size(max = 5000) String description,
        @Size(max = 255) String industry,
        @Size(max = 255) String location
) {
}
