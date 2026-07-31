package com.ats.platform.ai.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CandidateRankingResponse(
        UUID candidateProfileId,
        String fullName,
        String email,
        String headline,
        BigDecimal totalExperienceYears,
        int score,
        List<String> matchedRequiredSkills,
        List<String> missingRequiredSkills
) {
}
