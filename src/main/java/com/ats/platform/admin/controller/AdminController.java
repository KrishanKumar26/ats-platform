package com.ats.platform.admin.controller;

import com.ats.platform.admin.dto.AdminAnalyticsResponse;
import com.ats.platform.admin.dto.AdminUserResponse;
import com.ats.platform.admin.dto.AuditLogResponse;
import com.ats.platform.admin.dto.UpdateUserStatusRequest;
import com.ats.platform.admin.service.AdminService;
import com.ats.platform.application.dto.ApplicationResponse;
import com.ats.platform.application.entity.ApplicationStatus;
import com.ats.platform.audit.entity.AuditAction;
import com.ats.platform.common.dto.ApiResponse;
import com.ats.platform.job.dto.JobResponse;
import com.ats.platform.job.entity.JobStatus;
import com.ats.platform.recruiter.dto.CompanyResponse;
import com.ats.platform.security.UserPrincipal;
import com.ats.platform.user.entity.RoleName;
import com.ats.platform.user.entity.UserStatus;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/users")
    public ApiResponse<Page<AdminUserResponse>> listUsers(
            @RequestParam(required = false) RoleName role,
            @RequestParam(required = false) UserStatus status,
            @PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.ok(adminService.listUsers(role, status, pageable));
    }

    @PatchMapping("/users/{id}/status")
    public ApiResponse<AdminUserResponse> updateUserStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserStatusRequest request) {
        return ApiResponse.ok(adminService.updateUserStatus(principal.getId(), id, request.status()));
    }

    @GetMapping("/companies")
    public ApiResponse<Page<CompanyResponse>> listCompanies(
            @RequestParam(required = false) Boolean verified,
            @PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.ok(adminService.listCompanies(verified, pageable));
    }

    @PatchMapping("/companies/{id}/verify")
    public ApiResponse<CompanyResponse> verifyCompany(
            @AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return ApiResponse.ok(adminService.setCompanyVerified(principal.getId(), id, true));
    }

    @PatchMapping("/companies/{id}/unverify")
    public ApiResponse<CompanyResponse> unverifyCompany(
            @AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return ApiResponse.ok(adminService.setCompanyVerified(principal.getId(), id, false));
    }

    @GetMapping("/jobs")
    public ApiResponse<Page<JobResponse>> listJobs(
            @RequestParam(required = false) JobStatus status,
            @PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.ok(adminService.listJobs(status, pageable));
    }

    @PatchMapping("/jobs/{id}/close")
    public ApiResponse<JobResponse> closeJob(
            @AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return ApiResponse.ok(adminService.forceCloseJob(principal.getId(), id));
    }

    @DeleteMapping("/jobs/{id}")
    public ResponseEntity<Void> deleteJob(
            @AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        adminService.deleteJob(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/applications")
    public ApiResponse<Page<ApplicationResponse>> listApplications(
            @RequestParam(required = false) ApplicationStatus status,
            @PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.ok(adminService.listApplications(status, pageable));
    }

    @GetMapping("/analytics")
    public ApiResponse<AdminAnalyticsResponse> analytics() {
        return ApiResponse.ok(adminService.getAnalytics());
    }

    @GetMapping("/audit-logs")
    public ApiResponse<Page<AuditLogResponse>> auditLogs(
            @RequestParam(required = false) AuditAction action,
            @PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.ok(adminService.listAuditLogs(action, pageable));
    }
}
