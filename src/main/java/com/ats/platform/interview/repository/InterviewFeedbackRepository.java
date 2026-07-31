package com.ats.platform.interview.repository;

import com.ats.platform.interview.entity.InterviewFeedback;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewFeedbackRepository extends JpaRepository<InterviewFeedback, UUID> {

    List<InterviewFeedback> findByInterviewIdOrderByCreatedAtAsc(UUID interviewId);

    List<InterviewFeedback> findByInterviewIdAndSubmittedById(UUID interviewId, UUID submittedById);
}
