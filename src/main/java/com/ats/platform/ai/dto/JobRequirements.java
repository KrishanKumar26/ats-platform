package com.ats.platform.ai.dto;

import java.util.List;

/**
 * Decouples the AI layer from the {@code Job} JPA entity so an external AI/ML
 * provider can be swapped in later without depending on persistence types.
 */
public record JobRequirements(
        String title,
        String description,
        List<String> requiredSkills,
        List<String> optionalSkills,
        Integer minExperienceYears,
        Integer maxExperienceYears,
        String educationRequirement
) {
}
