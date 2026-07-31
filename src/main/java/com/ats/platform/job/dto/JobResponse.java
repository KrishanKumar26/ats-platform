package com.ats.platform.job.dto;

import com.ats.platform.job.entity.EmploymentType;
import com.ats.platform.job.entity.Job;
import com.ats.platform.job.entity.JobStatus;
import com.ats.platform.job.entity.LocationType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record JobResponse(
        UUID id,
        UUID companyId,
        String companyName,
        String title,
        String description,
        EmploymentType employmentType,
        LocationType locationType,
        String location,
        Integer minExperienceYears,
        Integer maxExperienceYears,
        String educationRequirement,
        JobStatus status,
        Instant publishedAt,
        Instant closedAt,
        List<JobSkillResponse> skills
) {
    public static JobResponse from(Job job, List<JobSkillResponse> skills) {
        return new JobResponse(
                job.getId(),
                job.getCompany().getId(),
                job.getCompany().getName(),
                job.getTitle(),
                job.getDescription(),
                job.getEmploymentType(),
                job.getLocationType(),
                job.getLocation(),
                job.getMinExperienceYears(),
                job.getMaxExperienceYears(),
                job.getEducationRequirement(),
                job.getStatus(),
                job.getPublishedAt(),
                job.getClosedAt(),
                skills
        );
    }
}
