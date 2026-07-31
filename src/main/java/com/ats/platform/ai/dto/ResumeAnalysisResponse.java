package com.ats.platform.ai.dto;

import com.ats.platform.ai.entity.ResumeAnalysis;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ResumeAnalysisResponse(
        UUID resumeId,
        List<String> skills,
        List<String> educationLines,
        List<String> experienceLines,
        Integer totalExperienceYearsDetected,
        Instant analyzedAt
) {
    public static ResumeAnalysisResponse from(ResumeAnalysis analysis) {
        return new ResumeAnalysisResponse(
                analysis.getResume().getId(),
                analysis.getSkills(),
                analysis.getEducationLines(),
                analysis.getExperienceLines(),
                analysis.getTotalExperienceYearsDetected(),
                analysis.getUpdatedAt()
        );
    }
}
