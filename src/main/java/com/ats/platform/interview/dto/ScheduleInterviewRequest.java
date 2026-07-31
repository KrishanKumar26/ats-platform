package com.ats.platform.interview.dto;

import com.ats.platform.interview.entity.InterviewMode;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record ScheduleInterviewRequest(
        @NotNull UUID applicationId,
        @NotNull @Future Instant scheduledAt,
        @Min(15) @Max(480) Integer durationMinutes,
        @NotNull InterviewMode mode,
        @Size(max = 500) String locationOrLink,
        @Size(max = 255) String interviewerName,
        @Size(max = 5000) String notes
) {
}
