package com.ats.platform.application.controller;

import com.ats.platform.application.dto.ApplicationResponse;
import com.ats.platform.application.dto.ApplicationStatusHistoryResponse;
import com.ats.platform.application.dto.ApplyRequest;
import com.ats.platform.application.dto.UpdateApplicationStatusRequest;
import com.ats.platform.application.entity.ApplicationStatus;
import com.ats.platform.application.service.ApplicationService;
import com.ats.platform.common.dto.ApiResponse;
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
@RequestMapping("/api/applications")
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationService applicationService;

    @PostMapping
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<ApiResponse<ApplicationResponse>> apply(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ApplyRequest request) {
        var response = applicationService.apply(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<List<ApplicationResponse>> mine(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(applicationService.listMine(principal.getId()));
    }

    @GetMapping
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<List<ApplicationResponse>> forJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam UUID jobId,
            @RequestParam(required = false) ApplicationStatus status) {
        return ApiResponse.ok(applicationService.listForJob(principal.getId(), jobId, status));
    }

    @GetMapping("/{id}")
    public ApiResponse<ApplicationResponse> get(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id) {
        return ApiResponse.ok(applicationService.getById(principal.getId(), id));
    }

    @GetMapping("/{id}/history")
    public ApiResponse<List<ApplicationStatusHistoryResponse>> history(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id) {
        return ApiResponse.ok(applicationService.getHistory(principal.getId(), id));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<ApplicationResponse> updateStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateApplicationStatusRequest request) {
        return ApiResponse.ok(applicationService.updateStatus(principal.getId(), id, request));
    }
}
