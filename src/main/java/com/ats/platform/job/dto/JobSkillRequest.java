package com.ats.platform.job.dto;

import jakarta.validation.constraints.NotBlank;

public record JobSkillRequest(@NotBlank String name, Boolean required) {

    public boolean requiredOrDefault() {
        return required == null || required;
    }
}
