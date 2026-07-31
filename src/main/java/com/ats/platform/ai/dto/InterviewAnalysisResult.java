package com.ats.platform.ai.dto;

import java.util.List;

public record InterviewAnalysisResult(
        Double averageRating,
        List<String> strengths,
        List<String> concerns,
        String recommendation
) {
}
