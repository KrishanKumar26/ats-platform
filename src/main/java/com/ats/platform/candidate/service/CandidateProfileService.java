package com.ats.platform.candidate.service;

import com.ats.platform.candidate.dto.AddCandidateSkillRequest;
import com.ats.platform.candidate.dto.CandidateProfileResponse;
import com.ats.platform.candidate.dto.CandidateSkillResponse;
import com.ats.platform.candidate.dto.UpdateCandidateProfileRequest;
import com.ats.platform.candidate.entity.CandidateProfile;
import com.ats.platform.candidate.entity.CandidateSkill;
import com.ats.platform.candidate.repository.CandidateProfileRepository;
import com.ats.platform.candidate.repository.CandidateSkillRepository;
import com.ats.platform.common.exception.ConflictException;
import com.ats.platform.common.exception.ResourceNotFoundException;
import com.ats.platform.skill.entity.Skill;
import com.ats.platform.skill.service.SkillService;
import com.ats.platform.user.entity.User;
import com.ats.platform.user.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CandidateProfileService {

    private final CandidateProfileRepository candidateProfileRepository;
    private final CandidateSkillRepository candidateSkillRepository;
    private final UserRepository userRepository;
    private final SkillService skillService;

    @Transactional
    public CandidateProfile getOrCreateProfile(UUID userId) {
        return candidateProfileRepository.findByUserId(userId)
                .orElseGet(() -> createProfile(userId));
    }

    private CandidateProfile createProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        CandidateProfile profile = new CandidateProfile();
        profile.setUser(user);
        return candidateProfileRepository.save(profile);
    }

    @Transactional
    public CandidateProfileResponse getProfileResponse(UUID userId) {
        CandidateProfile profile = getOrCreateProfile(userId);
        return toResponse(profile);
    }

    @Transactional
    public CandidateProfileResponse updateProfile(UUID userId, UpdateCandidateProfileRequest request) {
        CandidateProfile profile = getOrCreateProfile(userId);
        profile.setPhone(request.phone());
        profile.setLocation(request.location());
        profile.setHeadline(request.headline());
        profile.setSummary(request.summary());
        profile.setCurrentTitle(request.currentTitle());
        profile.setTotalExperienceYears(request.totalExperienceYears());
        candidateProfileRepository.save(profile);
        return toResponse(profile);
    }

    @Transactional
    public CandidateSkillResponse addSkill(UUID userId, AddCandidateSkillRequest request) {
        CandidateProfile profile = getOrCreateProfile(userId);
        Skill skill = skillService.findOrCreate(request.name());

        if (candidateSkillRepository.existsByCandidateProfileIdAndSkillId(profile.getId(), skill.getId())) {
            throw new ConflictException("This skill is already on your profile");
        }

        CandidateSkill candidateSkill = new CandidateSkill();
        candidateSkill.setCandidateProfile(profile);
        candidateSkill.setSkill(skill);
        candidateSkill.setProficiency(request.proficiency());
        candidateSkillRepository.save(candidateSkill);
        return CandidateSkillResponse.from(candidateSkill);
    }

    @Transactional
    public void removeSkill(UUID userId, UUID skillId) {
        CandidateProfile profile = getOrCreateProfile(userId);
        CandidateSkill candidateSkill = candidateSkillRepository
                .findByCandidateProfileIdAndSkillId(profile.getId(), skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found on your profile"));
        candidateSkillRepository.delete(candidateSkill);
    }

    private CandidateProfileResponse toResponse(CandidateProfile profile) {
        List<CandidateSkillResponse> skills = candidateSkillRepository
                .findByCandidateProfileIdOrderByCreatedAtAsc(profile.getId())
                .stream()
                .map(CandidateSkillResponse::from)
                .toList();
        return CandidateProfileResponse.from(profile, skills);
    }
}
