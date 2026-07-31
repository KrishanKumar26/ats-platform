package com.ats.platform.resume.dto;

import com.ats.platform.resume.entity.Resume;
import java.time.Instant;
import java.util.UUID;

public record ResumeResponse(
        UUID id,
        String fileName,
        String contentType,
        long fileSizeBytes,
        int version,
        boolean primary,
        Instant uploadedAt
) {
    public static ResumeResponse from(Resume resume) {
        return new ResumeResponse(
                resume.getId(),
                resume.getFileName(),
                resume.getContentType(),
                resume.getFileSizeBytes(),
                resume.getVersion(),
                resume.isPrimary(),
                resume.getCreatedAt()
        );
    }
}
