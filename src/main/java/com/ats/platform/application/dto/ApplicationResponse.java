package com.ats.platform.application.dto;

import com.ats.platform.application.entity.Application;
import com.ats.platform.application.entity.ApplicationStatus;
import java.time.Instant;
import java.util.UUID;

public record ApplicationResponse(
        UUID id,
        UUID jobId,
        String jobTitle,
        String companyName,
        UUID candidateProfileId,
        String candidateName,
        String candidateEmail,
        UUID resumeId,
        int resumeVersion,
        ApplicationStatus status,
        String coverNote,
        Integer atsScoreAtApply,
        Instant appliedAt,
        Instant updatedAt
) {
    public static ApplicationResponse from(Application application) {
        return new ApplicationResponse(
                application.getId(),
                application.getJob().getId(),
                application.getJob().getTitle(),
                application.getJob().getCompany().getName(),
                application.getCandidateProfile().getId(),
                application.getCandidateProfile().getUser().getFullName(),
                application.getCandidateProfile().getUser().getEmail(),
                application.getResume().getId(),
                application.getResume().getVersion(),
                application.getStatus(),
                application.getCoverNote(),
                application.getAtsScoreAtApply(),
                application.getCreatedAt(),
                application.getUpdatedAt()
        );
    }
}
