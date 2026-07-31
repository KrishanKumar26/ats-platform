package com.ats.platform.ai.repository;

import com.ats.platform.ai.entity.ResumeAnalysis;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysis, UUID> {

    Optional<ResumeAnalysis> findByResumeId(UUID resumeId);
}
