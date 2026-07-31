package com.ats.platform.interview.repository;

import com.ats.platform.interview.entity.Interview;
import com.ats.platform.interview.entity.InterviewStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface InterviewRepository extends JpaRepository<Interview, UUID> {

    List<Interview> findByApplicationIdOrderByScheduledAtDesc(UUID applicationId);

    @Query("select i from Interview i where i.application.candidateProfile.id = :candidateProfileId order by i.scheduledAt desc")
    List<Interview> findAllForCandidate(UUID candidateProfileId);

    long countByStatus(InterviewStatus status);
}
