package com.ats.platform.application.dto;

import com.ats.platform.application.entity.ApplicationStatus;
import com.ats.platform.application.entity.ApplicationStatusHistory;
import java.time.Instant;

public record ApplicationStatusHistoryResponse(
        ApplicationStatus fromStatus,
        ApplicationStatus toStatus,
        String changedByName,
        String note,
        Instant changedAt
) {
    public static ApplicationStatusHistoryResponse from(ApplicationStatusHistory history) {
        return new ApplicationStatusHistoryResponse(
                history.getFromStatus(),
                history.getToStatus(),
                history.getChangedBy().getFullName(),
                history.getNote(),
                history.getCreatedAt()
        );
    }
}
