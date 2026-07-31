package com.ats.platform.ai.repository;

import com.ats.platform.ai.entity.ResumeAnalysis;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysis, UUID> {

    Optional<ResumeAnalysis> findByResumeId(UUID resumeId);

    @Query("select ra from ResumeAnalysis ra where ra.resume.primary = true")
    List<ResumeAnalysis> findAllForPrimaryResumes();
}
