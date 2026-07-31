package com.ats.platform.interview.dto;

import com.ats.platform.interview.entity.Interview;
import com.ats.platform.interview.entity.InterviewMode;
import com.ats.platform.interview.entity.InterviewStatus;
import java.time.Instant;
import java.util.UUID;

public record InterviewResponse(
        UUID id,
        UUID applicationId,
        String jobTitle,
        String candidateName,
        Instant scheduledAt,
        int durationMinutes,
        InterviewMode mode,
        String locationOrLink,
        String interviewerName,
        String notes,
        InterviewStatus status
) {
    public static InterviewResponse from(Interview interview, boolean includeInternalNotes) {
        return new InterviewResponse(
                interview.getId(),
                interview.getApplication().getId(),
                interview.getApplication().getJob().getTitle(),
                interview.getApplication().getCandidateProfile().getUser().getFullName(),
                interview.getScheduledAt(),
                interview.getDurationMinutes(),
                interview.getMode(),
                interview.getLocationOrLink(),
                interview.getInterviewerName(),
                includeInternalNotes ? interview.getNotes() : null,
                interview.getStatus()
        );
    }
}
