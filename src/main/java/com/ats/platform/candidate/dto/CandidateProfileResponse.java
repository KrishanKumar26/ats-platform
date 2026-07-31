package com.ats.platform.candidate.dto;

import com.ats.platform.candidate.entity.CandidateProfile;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CandidateProfileResponse(
        UUID id,
        String email,
        String fullName,
        String phone,
        String location,
        String headline,
        String summary,
        String currentTitle,
        BigDecimal totalExperienceYears,
        List<CandidateSkillResponse> skills
) {
    public static CandidateProfileResponse from(CandidateProfile profile, List<CandidateSkillResponse> skills) {
        return new CandidateProfileResponse(
                profile.getId(),
                profile.getUser().getEmail(),
                profile.getUser().getFullName(),
                profile.getPhone(),
                profile.getLocation(),
                profile.getHeadline(),
                profile.getSummary(),
                profile.getCurrentTitle(),
                profile.getTotalExperienceYears(),
                skills
        );
    }
}
