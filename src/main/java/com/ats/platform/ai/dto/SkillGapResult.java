package com.ats.platform.ai.dto;

import java.util.List;

public record SkillGapResult(
        List<String> matchedSkills,
        List<String> missingRequiredSkills,
        List<String> missingOptionalSkills,
        double coveragePercentage
) {
}
