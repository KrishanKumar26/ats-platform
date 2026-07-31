package com.ats.platform.application.repository;

import com.ats.platform.application.entity.Application;
import com.ats.platform.application.entity.ApplicationStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    boolean existsByJobIdAndCandidateProfileId(UUID jobId, UUID candidateProfileId);

    List<Application> findByCandidateProfileIdOrderByCreatedAtDesc(UUID candidateProfileId);

    List<Application> findByJobIdOrderByCreatedAtDesc(UUID jobId);

    List<Application> findByJobIdAndStatusOrderByCreatedAtDesc(UUID jobId, ApplicationStatus status);

    Optional<Application> findByJobIdAndCandidateProfileId(UUID jobId, UUID candidateProfileId);

    Page<Application> findByStatusOrderByCreatedAtDesc(ApplicationStatus status, Pageable pageable);

    Page<Application> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByStatus(ApplicationStatus status);
}
