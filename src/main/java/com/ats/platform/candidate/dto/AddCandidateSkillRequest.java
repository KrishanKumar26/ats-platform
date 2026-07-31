package com.ats.platform.candidate.dto;

import com.ats.platform.candidate.entity.ProficiencyLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AddCandidateSkillRequest(
        @NotBlank String name,
        @NotNull ProficiencyLevel proficiency
) {
}
