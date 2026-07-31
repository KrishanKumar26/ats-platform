package com.ats.platform.candidate.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateCandidateProfileRequest(
        @Size(max = 30) String phone,
        @Size(max = 255) String location,
        @Size(max = 255) String headline,
        @Size(max = 5000) String summary,
        @Size(max = 255) String currentTitle,
        @DecimalMin("0.0") @DecimalMax("80.0") BigDecimal totalExperienceYears
) {
}
