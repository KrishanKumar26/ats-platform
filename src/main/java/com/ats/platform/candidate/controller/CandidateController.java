package com.ats.platform.candidate.controller;

import com.ats.platform.candidate.dto.AddCandidateSkillRequest;
import com.ats.platform.candidate.dto.CandidateProfileResponse;
import com.ats.platform.candidate.dto.CandidateSkillResponse;
import com.ats.platform.candidate.dto.UpdateCandidateProfileRequest;
import com.ats.platform.candidate.service.CandidateProfileService;
import com.ats.platform.common.dto.ApiResponse;
import com.ats.platform.security.UserPrincipal;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/candidates")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateController {

    private final CandidateProfileService candidateProfileService;

    @GetMapping("/me")
    public ApiResponse<CandidateProfileResponse> getMyProfile(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(candidateProfileService.getProfileResponse(principal.getId()));
    }

    @PutMapping("/me")
    public ApiResponse<CandidateProfileResponse> updateMyProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateCandidateProfileRequest request) {
        return ApiResponse.ok(candidateProfileService.updateProfile(principal.getId(), request));
    }

    @PostMapping("/me/skills")
    public ResponseEntity<ApiResponse<CandidateSkillResponse>> addSkill(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AddCandidateSkillRequest request) {
        var response = candidateProfileService.addSkill(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @DeleteMapping("/me/skills/{skillId}")
    public ResponseEntity<Void> removeSkill(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID skillId) {
        candidateProfileService.removeSkill(principal.getId(), skillId);
        return ResponseEntity.noContent().build();
    }
}
