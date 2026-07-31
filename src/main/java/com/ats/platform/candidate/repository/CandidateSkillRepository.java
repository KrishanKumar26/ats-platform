package com.ats.platform.candidate.repository;

import com.ats.platform.candidate.entity.CandidateSkill;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CandidateSkillRepository extends JpaRepository<CandidateSkill, UUID> {

    List<CandidateSkill> findByCandidateProfileIdOrderByCreatedAtAsc(UUID candidateProfileId);

    Optional<CandidateSkill> findByCandidateProfileIdAndSkillId(UUID candidateProfileId, UUID skillId);

    boolean existsByCandidateProfileIdAndSkillId(UUID candidateProfileId, UUID skillId);
}
