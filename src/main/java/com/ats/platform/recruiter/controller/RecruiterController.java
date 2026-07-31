package com.ats.platform.recruiter.controller;

import com.ats.platform.common.dto.ApiResponse;
import com.ats.platform.recruiter.dto.RecruiterProfileResponse;
import com.ats.platform.recruiter.dto.UpdateRecruiterProfileRequest;
import com.ats.platform.recruiter.service.RecruiterProfileService;
import com.ats.platform.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recruiters")
@RequiredArgsConstructor
@PreAuthorize("hasRole('RECRUITER')")
public class RecruiterController {

    private final RecruiterProfileService recruiterProfileService;

    @GetMapping("/me")
    public ApiResponse<RecruiterProfileResponse> getMyProfile(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(recruiterProfileService.getProfileResponse(principal.getId()));
    }

    @PutMapping("/me")
    public ApiResponse<RecruiterProfileResponse> updateMyProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateRecruiterProfileRequest request) {
        return ApiResponse.ok(recruiterProfileService.updateProfile(principal.getId(), request));
    }
}
