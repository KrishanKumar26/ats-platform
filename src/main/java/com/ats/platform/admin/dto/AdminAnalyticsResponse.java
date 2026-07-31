package com.ats.platform.admin.dto;

import java.util.Map;

public record AdminAnalyticsResponse(
        long totalCandidates,
        long totalRecruiters,
        long totalCompanies,
        long verifiedCompanies,
        Map<String, Long> jobsByStatus,
        Map<String, Long> applicationsByStatus,
        Map<String, Long> interviewsByStatus
) {
}
