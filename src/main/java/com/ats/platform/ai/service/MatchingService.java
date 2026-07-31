package com.ats.platform.ai.service;

import com.ats.platform.ai.AiService;
import com.ats.platform.ai.dto.AtsScoreResult;
import com.ats.platform.ai.dto.CandidateRankingResponse;
import com.ats.platform.ai.dto.JobRecommendationResponse;
import com.ats.platform.ai.dto.JobRequirements;
import com.ats.platform.ai.dto.ParsedResumeResult;
import com.ats.platform.ai.entity.ResumeAnalysis;
import com.ats.platform.ai.repository.ResumeAnalysisRepository;
import com.ats.platform.candidate.service.CandidateProfileService;
import com.ats.platform.common.exception.BadRequestException;
import com.ats.platform.job.entity.Job;
import com.ats.platform.job.entity.JobStatus;
import com.ats.platform.job.repository.JobRepository;
import com.ats.platform.job.service.JobService;
import com.ats.platform.resume.entity.Resume;
import com.ats.platform.resume.repository.ResumeRepository;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cross-domain AI matching: ranks published jobs for a candidate's resume, and
 * ranks the candidate pool for a recruiter's job. Both operations reuse the same
 * {@link AiService#scoreResume} used for a single on-demand ATS score, so a
 * candidate's ATS score for a job always matches the score behind these rankings.
 */
@Service
@RequiredArgsConstructor
public class MatchingService {

    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 50;

    private final AiService aiService;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final ResumeRepository resumeRepository;
    private final JobRepository jobRepository;
    private final JobService jobService;
    private final CandidateProfileService candidateProfileService;

    @Transactional
    public List<JobRecommendationResponse> recommendJobsForCandidate(UUID userId, Integer limit) {
        UUID candidateProfileId = candidateProfileService.getOrCreateProfile(userId).getId();
        Resume primaryResume = resumeRepository.findByCandidateProfileIdAndPrimaryTrue(candidateProfileId)
                .orElseThrow(() -> new BadRequestException("Upload a resume before requesting job recommendations"));
        ResumeAnalysis analysis = resumeAnalysisRepository.findByResumeId(primaryResume.getId())
                .orElseThrow(() -> new BadRequestException(
                        "Your resume has not finished analyzing yet. Try again shortly or POST /api/ai/resumes/{id}/reparse"));
        ParsedResumeResult parsed = toParsedResumeResult(analysis);

        return jobRepository.findByStatus(JobStatus.PUBLISHED).stream()
                .map(job -> scoreJob(job, parsed))
                .sorted(Comparator.comparingInt(JobRecommendationResponse::score).reversed())
                .limit(clampLimit(limit))
                .toList();
    }

    @Transactional
    public List<CandidateRankingResponse> rankCandidatesForJob(UUID userId, UUID jobId, Integer limit) {
        Job job = jobService.getOwnedJobEntity(userId, jobId);
        JobRequirements requirements = toJobRequirements(job);

        return resumeAnalysisRepository.findAllForPrimaryResumes().stream()
                .map(analysis -> scoreCandidate(analysis, requirements))
                .sorted(Comparator.comparingInt(CandidateRankingResponse::score).reversed())
                .limit(clampLimit(limit))
                .toList();
    }

    private JobRecommendationResponse scoreJob(Job job, ParsedResumeResult parsed) {
        JobRequirements requirements = toJobRequirements(job);
        AtsScoreResult result = aiService.scoreResume(parsed, requirements);
        return new JobRecommendationResponse(
                job.getId(), job.getTitle(), job.getCompany().getName(),
                result.score(), result.matchedRequiredSkills(), result.missingRequiredSkills());
    }

    private CandidateRankingResponse scoreCandidate(ResumeAnalysis analysis, JobRequirements requirements) {
        var candidateProfile = analysis.getResume().getCandidateProfile();
        AtsScoreResult result = aiService.scoreResume(toParsedResumeResult(analysis), requirements);
        return new CandidateRankingResponse(
                candidateProfile.getId(),
                candidateProfile.getUser().getFullName(),
                candidateProfile.getUser().getEmail(),
                candidateProfile.getHeadline(),
                candidateProfile.getTotalExperienceYears(),
                result.score(),
                result.matchedRequiredSkills(),
                result.missingRequiredSkills());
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

    private JobRequirements toJobRequirements(Job job) {
        List<String> requiredSkills = jobService.getSkillsForJob(job.getId()).stream()
                .filter(s -> s.required())
                .map(s -> s.name())
                .toList();
        List<String> optionalSkills = jobService.getSkillsForJob(job.getId()).stream()
                .filter(s -> !s.required())
                .map(s -> s.name())
                .toList();
        return new JobRequirements(
                job.getTitle(), job.getDescription(), requiredSkills, optionalSkills,
                job.getMinExperienceYears(), job.getMaxExperienceYears(), job.getEducationRequirement());
    }

    private int clampLimit(Integer limit) {
        int value = limit == null ? DEFAULT_LIMIT : limit;
        return Math.max(1, Math.min(MAX_LIMIT, value));
    }
}
