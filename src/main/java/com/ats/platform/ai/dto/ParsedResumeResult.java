package com.ats.platform.ai.dto;

import java.util.List;

public record ParsedResumeResult(
        String rawText,
        List<String> skills,
        List<String> educationLines,
        List<String> experienceLines,
        List<String> keywords,
        Integer totalExperienceYearsDetected
) {
}
