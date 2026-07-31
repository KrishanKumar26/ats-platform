package com.ats.platform.interview.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record RescheduleInterviewRequest(
        @NotNull @Future Instant scheduledAt,
        @Min(15) @Max(480) Integer durationMinutes
) {
}
