package com.ats.platform.recruiter.dto;

import com.ats.platform.recruiter.entity.Company;
import java.util.UUID;

public record CompanyResponse(
        UUID id,
        String name,
        String website,
        String description,
        String industry,
        String location,
        boolean verified
) {
    public static CompanyResponse from(Company company) {
        return new CompanyResponse(
                company.getId(),
                company.getName(),
                company.getWebsite(),
                company.getDescription(),
                company.getIndustry(),
                company.getLocation(),
                company.isVerified()
        );
    }
}
