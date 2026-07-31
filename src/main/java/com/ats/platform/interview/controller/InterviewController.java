package com.ats.platform.interview.controller;

import com.ats.platform.common.dto.ApiResponse;
import com.ats.platform.interview.dto.InterviewFeedbackResponse;
import com.ats.platform.interview.dto.InterviewResponse;
import com.ats.platform.interview.dto.RescheduleInterviewRequest;
import com.ats.platform.interview.dto.ScheduleInterviewRequest;
import com.ats.platform.interview.dto.SubmitFeedbackRequest;
import com.ats.platform.interview.service.InterviewService;
import com.ats.platform.security.UserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/interviews")
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<ApiResponse<InterviewResponse>> schedule(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ScheduleInterviewRequest request) {
        var response = interviewService.schedule(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<List<InterviewResponse>> mine(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(interviewService.listMine(principal.getId()));
    }

    @GetMapping("/application/{applicationId}")
    public ApiResponse<List<InterviewResponse>> forApplication(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID applicationId) {
        return ApiResponse.ok(interviewService.listForApplication(principal.getId(), applicationId));
    }

    @GetMapping("/{id}")
    public ApiResponse<InterviewResponse> get(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return ApiResponse.ok(interviewService.getById(principal.getId(), id));
    }

    @PatchMapping("/{id}/reschedule")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<InterviewResponse> reschedule(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody RescheduleInterviewRequest request) {
        return ApiResponse.ok(interviewService.reschedule(principal.getId(), id, request));
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<InterviewResponse> cancel(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return ApiResponse.ok(interviewService.cancel(principal.getId(), id));
    }

    @PatchMapping("/{id}/complete")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<InterviewResponse> complete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return ApiResponse.ok(interviewService.complete(principal.getId(), id));
    }

    @PostMapping("/{id}/feedback")
    public ResponseEntity<ApiResponse<InterviewFeedbackResponse>> submitFeedback(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody SubmitFeedbackRequest request) {
        var response = interviewService.submitFeedback(principal.getId(), id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping("/{id}/feedback")
    public ApiResponse<List<InterviewFeedbackResponse>> listFeedback(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id) {
        return ApiResponse.ok(interviewService.listFeedback(principal.getId(), id));
    }
}
