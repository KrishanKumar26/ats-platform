package com.ats.platform.job.repository;

import com.ats.platform.job.entity.Job;
import com.ats.platform.job.entity.JobStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface JobRepository extends JpaRepository<Job, UUID>, JpaSpecificationExecutor<Job> {

    List<Job> findByCompanyIdOrderByCreatedAtDesc(UUID companyId);

    List<Job> findByStatus(JobStatus status);
}
