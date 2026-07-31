package com.ats.platform.ai.controller;

import com.ats.platform.ai.dto.AtsScoreResult;
import com.ats.platform.ai.dto.ResumeAnalysisResponse;
import com.ats.platform.ai.dto.SkillGapResult;
import com.ats.platform.ai.service.ResumeAnalysisService;
import com.ats.platform.common.dto.ApiResponse;
import com.ats.platform.security.UserPrincipal;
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
@PreAuthorize("hasRole('CANDIDATE')")
public class AiController {

    private final ResumeAnalysisService resumeAnalysisService;

    @GetMapping("/resumes/{resumeId}/analysis")
    public ApiResponse<ResumeAnalysisResponse> getAnalysis(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID resumeId) {
        return ApiResponse.ok(resumeAnalysisService.getAnalysis(principal.getId(), resumeId));
    }

    @PostMapping("/resumes/{resumeId}/reparse")
    public ApiResponse<ResumeAnalysisResponse> reparse(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID resumeId) {
        return ApiResponse.ok(resumeAnalysisService.reparse(principal.getId(), resumeId));
    }

    @GetMapping("/ats-score")
    public ApiResponse<AtsScoreResult> atsScore(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam UUID resumeId,
            @RequestParam UUID jobId) {
        return ApiResponse.ok(resumeAnalysisService.computeAtsScore(principal.getId(), resumeId, jobId));
    }

    @GetMapping("/skill-gap")
    public ApiResponse<SkillGapResult> skillGap(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam UUID resumeId,
            @RequestParam UUID jobId) {
        return ApiResponse.ok(resumeAnalysisService.computeSkillGap(principal.getId(), resumeId, jobId));
    }
}
