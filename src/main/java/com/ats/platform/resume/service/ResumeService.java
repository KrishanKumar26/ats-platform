package com.ats.platform.resume.service;

import com.ats.platform.ai.service.ResumeAnalysisService;
import com.ats.platform.candidate.entity.CandidateProfile;
import com.ats.platform.candidate.service.CandidateProfileService;
import com.ats.platform.common.exception.ForbiddenException;
import com.ats.platform.common.exception.ResourceNotFoundException;
import com.ats.platform.resume.dto.ResumeResponse;
import com.ats.platform.resume.entity.Resume;
import com.ats.platform.resume.repository.ResumeRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class ResumeService {

    private final ResumeRepository resumeRepository;
    private final CandidateProfileService candidateProfileService;
    private final FileStorageService fileStorageService;
    private final ResumeAnalysisService resumeAnalysisService;

    @Transactional
    public ResumeResponse upload(UUID userId, MultipartFile file) {
        CandidateProfile profile = candidateProfileService.getOrCreateProfile(userId);

        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read uploaded resume", e);
        }

        String storagePath = fileStorageService.store(file, profile.getId());
        int nextVersion = resumeRepository.findMaxVersion(profile.getId()) + 1;
        resumeRepository.clearPrimaryForCandidate(profile.getId());

        Resume resume = new Resume();
        resume.setCandidateProfile(profile);
        resume.setFileName(sanitizedFileName(file.getOriginalFilename()));
        resume.setStoragePath(storagePath);
        resume.setContentType(file.getContentType() != null ? file.getContentType() : "application/octet-stream");
        resume.setFileSizeBytes(file.getSize());
        resume.setVersion(nextVersion);
        resume.setPrimary(true);
        resumeRepository.save(resume);

        resumeAnalysisService.analyzeAndPersist(resume, fileBytes, extensionOf(resume.getFileName()));

        return ResumeResponse.from(resume);
    }

    private String extensionOf(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        return dotIndex >= 0 ? fileName.substring(dotIndex + 1) : "";
    }

    @Transactional
    public List<ResumeResponse> listForCandidate(UUID userId) {
        CandidateProfile profile = candidateProfileService.getOrCreateProfile(userId);
        return resumeRepository.findByCandidateProfileIdOrderByVersionDesc(profile.getId())
                .stream()
                .map(ResumeResponse::from)
                .toList();
    }

    @Transactional
    public ResumeResponse setPrimary(UUID userId, UUID resumeId) {
        CandidateProfile profile = candidateProfileService.getOrCreateProfile(userId);
        Resume resume = getOwnedResume(profile.getId(), resumeId);
        resumeRepository.clearPrimaryForCandidate(profile.getId());
        resume.setPrimary(true);
        resumeRepository.save(resume);
        return ResumeResponse.from(resume);
    }

    @Transactional
    public void delete(UUID userId, UUID resumeId) {
        CandidateProfile profile = candidateProfileService.getOrCreateProfile(userId);
        Resume resume = getOwnedResume(profile.getId(), resumeId);
        fileStorageService.delete(resume.getStoragePath());
        resumeRepository.delete(resume);
    }

    @Transactional
    public ResumeDownload download(UUID userId, UUID resumeId) {
        CandidateProfile profile = candidateProfileService.getOrCreateProfile(userId);
        Resume resume = getOwnedResume(profile.getId(), resumeId);
        Resource resource = fileStorageService.load(resume.getStoragePath());
        return new ResumeDownload(resource, resume.getFileName(), resume.getContentType());
    }

    private Resume getOwnedResume(UUID candidateProfileId, UUID resumeId) {
        Resume resume = resumeRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
        if (!resume.getCandidateProfile().getId().equals(candidateProfileId)) {
            throw new ForbiddenException("You do not have access to this resume");
        }
        return resume;
    }

    private String sanitizedFileName(String originalFilename) {
        return originalFilename == null ? "resume" : originalFilename.replaceAll("[\\\\/]", "_");
    }

    public record ResumeDownload(Resource resource, String fileName, String contentType) {
    }
}
