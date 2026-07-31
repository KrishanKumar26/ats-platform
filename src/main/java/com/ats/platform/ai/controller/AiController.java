package com.ats.platform.ai.controller;

import com.ats.platform.ai.dto.AtsScoreResult;
import com.ats.platform.ai.dto.CandidateRankingResponse;
import com.ats.platform.ai.dto.InterviewAnalysisResult;
import com.ats.platform.ai.dto.JobRecommendationResponse;
import com.ats.platform.ai.dto.ResumeAnalysisResponse;
import com.ats.platform.ai.dto.SkillGapResult;
import com.ats.platform.ai.service.MatchingService;
import com.ats.platform.ai.service.ResumeAnalysisService;
import com.ats.platform.common.dto.ApiResponse;
import com.ats.platform.interview.service.InterviewService;
import com.ats.platform.security.UserPrincipal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final ResumeAnalysisService resumeAnalysisService;
    private final MatchingService matchingService;
    private final InterviewService interviewService;

    @GetMapping("/resumes/{resumeId}/analysis")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<ResumeAnalysisResponse> getAnalysis(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID resumeId) {
        return ApiResponse.ok(resumeAnalysisService.getAnalysis(principal.getId(), resumeId));
    }

    @PostMapping("/resumes/{resumeId}/reparse")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<ResumeAnalysisResponse> reparse(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID resumeId) {
        return ApiResponse.ok(resumeAnalysisService.reparse(principal.getId(), resumeId));
    }

    @GetMapping("/ats-score")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<AtsScoreResult> atsScore(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam UUID resumeId,
            @RequestParam UUID jobId) {
        return ApiResponse.ok(resumeAnalysisService.computeAtsScore(principal.getId(), resumeId, jobId));
    }

    @GetMapping("/skill-gap")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<SkillGapResult> skillGap(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam UUID resumeId,
            @RequestParam UUID jobId) {
        return ApiResponse.ok(resumeAnalysisService.computeSkillGap(principal.getId(), resumeId, jobId));
    }

    @GetMapping("/recommendations/jobs")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<List<JobRecommendationResponse>> recommendedJobs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Integer limit) {
        return ApiResponse.ok(matchingService.recommendJobsForCandidate(principal.getId(), limit));
    }

    @GetMapping("/recommendations/candidates")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<List<CandidateRankingResponse>> rankedCandidates(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam UUID jobId,
            @RequestParam(required = false) Integer limit) {
        return ApiResponse.ok(matchingService.rankCandidatesForJob(principal.getId(), jobId, limit));
    }

    @GetMapping("/interviews/{interviewId}/analysis")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<InterviewAnalysisResult> interviewAnalysis(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID interviewId) {
        return ApiResponse.ok(interviewService.analyzeFeedback(principal.getId(), interviewId));
    }
}
