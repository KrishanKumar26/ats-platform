package com.ats.platform.job.repository;

import com.ats.platform.job.entity.JobSkill;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobSkillRepository extends JpaRepository<JobSkill, UUID> {

    List<JobSkill> findByJobIdOrderByCreatedAtAsc(UUID jobId);

    void deleteByJobId(UUID jobId);
}
