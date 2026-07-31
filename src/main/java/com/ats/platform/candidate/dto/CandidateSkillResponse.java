package com.ats.platform.candidate.dto;

import com.ats.platform.candidate.entity.CandidateSkill;
import com.ats.platform.candidate.entity.ProficiencyLevel;
import java.util.UUID;

public record CandidateSkillResponse(UUID skillId, String name, ProficiencyLevel proficiency) {

    public static CandidateSkillResponse from(CandidateSkill candidateSkill) {
        return new CandidateSkillResponse(
                candidateSkill.getSkill().getId(),
                candidateSkill.getSkill().getName(),
                candidateSkill.getProficiency()
        );
    }
}
