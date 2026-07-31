package com.ats.platform.job.dto;

import com.ats.platform.job.entity.EmploymentType;
import com.ats.platform.job.entity.LocationType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateJobRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 10000) String description,
        @NotNull EmploymentType employmentType,
        @NotNull LocationType locationType,
        @Size(max = 255) String location,
        @PositiveOrZero Integer minExperienceYears,
        @PositiveOrZero Integer maxExperienceYears,
        @Size(max = 500) String educationRequirement,
        @Valid List<JobSkillRequest> skills
) {
}
