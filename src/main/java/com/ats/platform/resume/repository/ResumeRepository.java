package com.ats.platform.resume.repository;

import com.ats.platform.resume.entity.Resume;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ResumeRepository extends JpaRepository<Resume, UUID> {

    List<Resume> findByCandidateProfileIdOrderByVersionDesc(UUID candidateProfileId);

    Optional<Resume> findByCandidateProfileIdAndPrimaryTrue(UUID candidateProfileId);

    @Query("select coalesce(max(r.version), 0) from Resume r where r.candidateProfile.id = :candidateProfileId")
    int findMaxVersion(UUID candidateProfileId);

    @Modifying
    @Query("update Resume r set r.primary = false where r.candidateProfile.id = :candidateProfileId and r.primary = true")
    void clearPrimaryForCandidate(UUID candidateProfileId);
}
