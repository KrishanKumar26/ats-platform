package com.ats.platform.ai.dto;

import java.util.List;

public record AtsScoreResult(
        int score,
        List<String> matchedRequiredSkills,
        List<String> matchedOptionalSkills,
        List<String> missingRequiredSkills,
        List<String> strengths,
        List<String> weaknesses,
        List<String> suggestions
) {
}
