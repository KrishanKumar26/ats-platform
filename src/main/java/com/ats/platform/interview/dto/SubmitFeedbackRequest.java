package com.ats.platform.interview.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record SubmitFeedbackRequest(
        @Min(1) @Max(5) Integer rating,
        @Size(max = 5000) String comments
) {
}
