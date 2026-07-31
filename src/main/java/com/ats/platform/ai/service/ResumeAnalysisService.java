package com.ats.platform.ai.service;

import com.ats.platform.ai.AiService;
import com.ats.platform.ai.dto.AtsScoreResult;
import com.ats.platform.ai.dto.JobRequirements;
import com.ats.platform.ai.dto.ParsedResumeResult;
import com.ats.platform.ai.dto.ResumeAnalysisResponse;
import com.ats.platform.ai.dto.SkillGapResult;
import com.ats.platform.ai.entity.ResumeAnalysis;
import com.ats.platform.ai.repository.ResumeAnalysisRepository;
import com.ats.platform.candidate.entity.CandidateProfile;
import com.ats.platform.candidate.service.CandidateProfileService;
import com.ats.platform.common.exception.ForbiddenException;
import com.ats.platform.common.exception.ResourceNotFoundException;
import com.ats.platform.job.entity.Job;
import com.ats.platform.job.service.JobService;
import com.ats.platform.resume.entity.Resume;
import com.ats.platform.resume.repository.ResumeRepository;
import com.ats.platform.resume.service.FileStorageService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ResumeAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(ResumeAnalysisService.class);
    private static final int MAX_STORED_TEXT_LENGTH = 50_000;

    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final AiService aiService;
    private final ResumeRepository resumeRepository;
    private final CandidateProfileService candidateProfileService;
    private final FileStorageService fileStorageService;
    private final JobService jobService;

    /**
     * Runs on every resume upload. Parsing failures (corrupt file content, etc.)
     * must never block the upload itself — the resume is still stored and usable
     * even if AI parsing could not extract anything from it.
     */
    @Transactional
    public void analyzeAndPersist(Resume resume, byte[] fileBytes, String extension) {
        try {
            ParsedResumeResult parsed = aiService.parseResume(fileBytes, extension);
            persist(resume, parsed);
        } catch (Exception e) {
            log.warn("Resume parsing failed for resume {}: {}", resume.getId(), e.getMessage());
        }
    }

    @Transactional
    public ResumeAnalysisResponse reparse(UUID userId, UUID resumeId) {
        Resume resume = requireOwnedResume(userId, resumeId);
        byte[] fileBytes = fileStorageService.readBytes(resume.getStoragePath());
        String extension = extensionOf(resume.getFileName());
        ParsedResumeResult parsed = aiService.parseResume(fileBytes, extension);
        ResumeAnalysis analysis = persist(resume, parsed);
        return ResumeAnalysisResponse.from(analysis);
    }

    @Transactional
    public ResumeAnalysisResponse getAnalysis(UUID userId, UUID resumeId) {
        requireOwnedResume(userId, resumeId);
        ResumeAnalysis analysis = resumeAnalysisRepository.findByResumeId(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "This resume has not been analyzed yet. Try POST /api/ai/resumes/{id}/reparse"));
        return ResumeAnalysisResponse.from(analysis);
    }

    @Transactional
    public AtsScoreResult computeAtsScore(UUID userId, UUID resumeId, UUID jobId) {
        ParsedResumeResult parsed = toParsedResumeResult(requireAnalysis(userId, resumeId));
        JobRequirements requirements = toJobRequirements(jobService.getJobEntityForViewer(userId, jobId), jobId);
        return aiService.scoreResume(parsed, requirements);
    }

    @Transactional
    public SkillGapResult computeSkillGap(UUID userId, UUID resumeId, UUID jobId) {
        ParsedResumeResult parsed = toParsedResumeResult(requireAnalysis(userId, resumeId));
        JobRequirements requirements = toJobRequirements(jobService.getJobEntityForViewer(userId, jobId), jobId);
        return aiService.analyzeSkillGap(parsed, requirements);
    }

    private ResumeAnalysis requireAnalysis(UUID userId, UUID resumeId) {
        requireOwnedResume(userId, resumeId);
        return resumeAnalysisRepository.findByResumeId(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "This resume has not been analyzed yet. Try POST /api/ai/resumes/{id}/reparse"));
    }

    private Resume requireOwnedResume(UUID userId, UUID resumeId) {
        CandidateProfile profile = candidateProfileService.getOrCreateProfile(userId);
        Resume resume = resumeRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
        if (!resume.getCandidateProfile().getId().equals(profile.getId())) {
            throw new ForbiddenException("You do not have access to this resume");
        }
        return resume;
    }

    private ResumeAnalysis persist(Resume resume, ParsedResumeResult parsed) {
        ResumeAnalysis analysis = resumeAnalysisRepository.findByResumeId(resume.getId())
                .orElseGet(() -> {
                    ResumeAnalysis newAnalysis = new ResumeAnalysis();
                    newAnalysis.setResume(resume);
                    return newAnalysis;
                });
        analysis.setRawText(truncate(parsed.rawText()));
        analysis.setSkills(parsed.skills());
        analysis.setEducationLines(parsed.educationLines());
        analysis.setExperienceLines(parsed.experienceLines());
        analysis.setTotalExperienceYearsDetected(parsed.totalExperienceYearsDetected());
        return resumeAnalysisRepository.save(analysis);
    }

    private ParsedResumeResult toParsedResumeResult(ResumeAnalysis analysis) {
        return new ParsedResumeResult(
                analysis.getRawText(),
                analysis.getSkills(),
                analysis.getEducationLines(),
                analysis.getExperienceLines(),
                analysis.getSkills(),
                analysis.getTotalExperienceYearsDetected()
        );
    }

    private JobRequirements toJobRequirements(Job job, UUID jobId) {
        List<String> requiredSkills = jobService.getSkillsForJob(jobId).stream()
                .filter(s -> s.required())
                .map(s -> s.name())
                .toList();
        List<String> optionalSkills = jobService.getSkillsForJob(jobId).stream()
                .filter(s -> !s.required())
                .map(s -> s.name())
                .toList();
        return new JobRequirements(
                job.getTitle(),
                job.getDescription(),
                requiredSkills,
                optionalSkills,
                job.getMinExperienceYears(),
                job.getMaxExperienceYears(),
                job.getEducationRequirement()
        );
    }

    private String extensionOf(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        return dotIndex >= 0 ? fileName.substring(dotIndex + 1) : "";
    }

    private String truncate(String text) {
        return text.length() > MAX_STORED_TEXT_LENGTH ? text.substring(0, MAX_STORED_TEXT_LENGTH) : text;
    }
}
