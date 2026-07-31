package com.ats.platform.application.dto;

import com.ats.platform.application.entity.ApplicationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateApplicationStatusRequest(
        @NotNull ApplicationStatus status,
        @Size(max = 1000) String note
) {
}
