package com.ats.platform.job.controller;

import com.ats.platform.common.dto.ApiResponse;
import com.ats.platform.job.dto.CreateJobRequest;
import com.ats.platform.job.dto.JobResponse;
import com.ats.platform.job.entity.EmploymentType;
import com.ats.platform.job.entity.LocationType;
import com.ats.platform.job.service.JobService;
import com.ats.platform.security.UserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobService jobService;

    @GetMapping
    public ApiResponse<Page<JobResponse>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) EmploymentType employmentType,
            @RequestParam(required = false) LocationType locationType,
            @RequestParam(required = false) Integer experienceYears,
            @RequestParam(required = false) List<String> skills,
            @PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.ok(jobService.search(keyword, location, employmentType, locationType, experienceYears, skills, pageable));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<List<JobResponse>> myJobs(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(jobService.myJobs(principal.getId()));
    }

    @GetMapping("/{id}")
    public ApiResponse<JobResponse> get(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return ApiResponse.ok(jobService.getForViewer(principal.getId(), id));
    }

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<ApiResponse<JobResponse>> create(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateJobRequest request) {
        var response = jobService.create(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<JobResponse> update(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody CreateJobRequest request) {
        return ApiResponse.ok(jobService.update(principal.getId(), id, request));
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<JobResponse> publish(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return ApiResponse.ok(jobService.publish(principal.getId(), id));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<JobResponse> close(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return ApiResponse.ok(jobService.close(principal.getId(), id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        jobService.delete(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
