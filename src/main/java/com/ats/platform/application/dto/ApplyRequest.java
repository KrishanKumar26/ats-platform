package com.ats.platform.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ApplyRequest(
        @NotNull UUID jobId,
        UUID resumeId,
        @Size(max = 5000) String coverNote
) {
}
