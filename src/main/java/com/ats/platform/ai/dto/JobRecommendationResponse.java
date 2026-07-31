package com.ats.platform.ai.dto;

import java.util.List;
import java.util.UUID;

public record JobRecommendationResponse(
        UUID jobId,
        String title,
        String companyName,
        int score,
        List<String> matchedRequiredSkills,
        List<String> missingRequiredSkills
) {
}
