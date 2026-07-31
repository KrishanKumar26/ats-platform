package com.ats.platform.interview.dto;

import com.ats.platform.interview.entity.InterviewFeedback;
import java.time.Instant;
import java.util.UUID;

public record InterviewFeedbackResponse(
        UUID id,
        String submittedByName,
        Integer rating,
        String comments,
        Instant submittedAt
) {
    public static InterviewFeedbackResponse from(InterviewFeedback feedback) {
        return new InterviewFeedbackResponse(
                feedback.getId(),
                feedback.getSubmittedBy().getFullName(),
                feedback.getRating(),
                feedback.getComments(),
                feedback.getCreatedAt()
        );
    }
}
