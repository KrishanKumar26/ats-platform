package com.ats.platform.recruiter.service;

import com.ats.platform.common.exception.BadRequestException;
import com.ats.platform.common.exception.ResourceNotFoundException;
import com.ats.platform.recruiter.dto.CompanyResponse;
import com.ats.platform.recruiter.dto.CreateOrUpdateCompanyRequest;
import com.ats.platform.recruiter.dto.RecruiterProfileResponse;
import com.ats.platform.recruiter.dto.UpdateRecruiterProfileRequest;
import com.ats.platform.recruiter.entity.Company;
import com.ats.platform.recruiter.entity.RecruiterProfile;
import com.ats.platform.recruiter.repository.CompanyRepository;
import com.ats.platform.recruiter.repository.RecruiterProfileRepository;
import com.ats.platform.user.entity.User;
import com.ats.platform.user.repository.UserRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RecruiterProfileService {

    private final RecruiterProfileRepository recruiterProfileRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;

    @Transactional
    public RecruiterProfile getOrCreateProfile(UUID userId) {
        return recruiterProfileRepository.findByUserId(userId)
                .orElseGet(() -> createProfile(userId));
    }

    @Transactional(readOnly = true)
    public java.util.Optional<RecruiterProfile> findProfile(UUID userId) {
        return recruiterProfileRepository.findByUserId(userId);
    }

    private RecruiterProfile createProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        RecruiterProfile profile = new RecruiterProfile();
        profile.setUser(user);
        return recruiterProfileRepository.save(profile);
    }

    @Transactional
    public RecruiterProfileResponse getProfileResponse(UUID userId) {
        return RecruiterProfileResponse.from(getOrCreateProfile(userId));
    }

    @Transactional
    public RecruiterProfileResponse updateProfile(UUID userId, UpdateRecruiterProfileRequest request) {
        RecruiterProfile profile = getOrCreateProfile(userId);
        profile.setJobTitle(request.jobTitle());
        profile.setPhone(request.phone());
        recruiterProfileRepository.save(profile);
        return RecruiterProfileResponse.from(profile);
    }

    @Transactional
    public CompanyResponse createCompany(UUID userId, CreateOrUpdateCompanyRequest request) {
        RecruiterProfile profile = getOrCreateProfile(userId);
        if (profile.getCompany() != null) {
            throw new BadRequestException("You already belong to a company");
        }

        Company company = new Company();
        applyRequest(company, request);
        companyRepository.save(company);

        profile.setCompany(company);
        recruiterProfileRepository.save(profile);

        return CompanyResponse.from(company);
    }

    @Transactional
    public CompanyResponse updateCompany(UUID userId, UUID companyId, CreateOrUpdateCompanyRequest request) {
        RecruiterProfile profile = getOrCreateProfile(userId);
        requireOwnCompany(profile, companyId);

        Company company = profile.getCompany();
        applyRequest(company, request);
        companyRepository.save(company);
        return CompanyResponse.from(company);
    }

    @Transactional
    public CompanyResponse getCompany(UUID companyId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        return CompanyResponse.from(company);
    }

    public void requireOwnCompany(RecruiterProfile profile, UUID companyId) {
        if (profile.getCompany() == null || !profile.getCompany().getId().equals(companyId)) {
            throw new com.ats.platform.common.exception.ForbiddenException("You do not have access to this company");
        }
    }

    private void applyRequest(Company company, CreateOrUpdateCompanyRequest request) {
        company.setName(request.name());
        company.setWebsite(request.website());
        company.setDescription(request.description());
        company.setIndustry(request.industry());
        company.setLocation(request.location());
    }
}
