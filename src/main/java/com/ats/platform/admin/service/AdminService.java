package com.ats.platform.admin.service;

import com.ats.platform.admin.dto.AdminAnalyticsResponse;
import com.ats.platform.admin.dto.AdminUserResponse;
import com.ats.platform.admin.dto.AuditLogResponse;
import com.ats.platform.application.dto.ApplicationResponse;
import com.ats.platform.application.entity.Application;
import com.ats.platform.application.entity.ApplicationStatus;
import com.ats.platform.application.repository.ApplicationRepository;
import com.ats.platform.audit.entity.AuditAction;
import com.ats.platform.audit.repository.AuditLogRepository;
import com.ats.platform.audit.service.AuditLogService;
import com.ats.platform.common.exception.BadRequestException;
import com.ats.platform.common.exception.ResourceNotFoundException;
import com.ats.platform.interview.entity.InterviewStatus;
import com.ats.platform.interview.repository.InterviewRepository;
import com.ats.platform.job.dto.JobResponse;
import com.ats.platform.job.dto.JobSkillResponse;
import com.ats.platform.job.entity.Job;
import com.ats.platform.job.entity.JobStatus;
import com.ats.platform.job.repository.JobRepository;
import com.ats.platform.job.repository.JobSkillRepository;
import com.ats.platform.recruiter.dto.CompanyResponse;
import com.ats.platform.recruiter.entity.Company;
import com.ats.platform.recruiter.repository.CompanyRepository;
import com.ats.platform.user.entity.RoleName;
import com.ats.platform.user.entity.User;
import com.ats.platform.user.entity.UserStatus;
import com.ats.platform.user.repository.UserRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final JobRepository jobRepository;
    private final JobSkillRepository jobSkillRepository;
    private final ApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final AuditLogService auditLogService;
    private final AuditLogRepository auditLogRepository;

    @Transactional
    public Page<AdminUserResponse> listUsers(RoleName role, UserStatus status, Pageable pageable) {
        return userRepository.findAll(UserSpecifications.matching(role, status), pageable)
                .map(AdminUserResponse::from);
    }

    @Transactional
    public AdminUserResponse updateUserStatus(UUID adminUserId, UUID targetUserId, UserStatus newStatus) {
        if (adminUserId.equals(targetUserId)) {
            throw new BadRequestException("You cannot change the status of your own account");
        }
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        UserStatus previousStatus = user.getStatus();
        user.setStatus(newStatus);
        userRepository.save(user);

        auditLogService.record(adminUserId, actorEmail(adminUserId), AuditAction.USER_STATUS_CHANGED,
                "USER", user.getId(), previousStatus + " -> " + newStatus);

        return AdminUserResponse.from(user);
    }

    @Transactional
    public Page<CompanyResponse> listCompanies(Boolean verified, Pageable pageable) {
        Page<Company> companies = verified == null
                ? companyRepository.findAll(pageable)
                : companyRepository.findByVerified(verified, pageable);
        return companies.map(CompanyResponse::from);
    }

    @Transactional
    public CompanyResponse setCompanyVerified(UUID adminUserId, UUID companyId, boolean verified) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        company.setVerified(verified);
        companyRepository.save(company);

        auditLogService.record(adminUserId, actorEmail(adminUserId),
                verified ? AuditAction.COMPANY_VERIFIED : AuditAction.COMPANY_UNVERIFIED,
                "COMPANY", company.getId(), company.getName());

        return CompanyResponse.from(company);
    }

    @Transactional
    public Page<JobResponse> listJobs(JobStatus status, Pageable pageable) {
        Page<Job> jobs = status == null
                ? jobRepository.findAll(pageable)
                : jobRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        return jobs.map(this::toJobResponse);
    }

    @Transactional
    public JobResponse forceCloseJob(UUID adminUserId, UUID jobId) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found"));
        job.setStatus(JobStatus.CLOSED);
        job.setClosedAt(Instant.now());
        jobRepository.save(job);

        auditLogService.record(adminUserId, actorEmail(adminUserId), AuditAction.JOB_FORCE_CLOSED,
                "JOB", job.getId(), job.getTitle());

        return toJobResponse(job);
    }

    @Transactional
    public void deleteJob(UUID adminUserId, UUID jobId) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found"));

        auditLogService.record(adminUserId, actorEmail(adminUserId), AuditAction.JOB_DELETED_BY_ADMIN,
                "JOB", job.getId(), job.getTitle());

        jobRepository.delete(job);
    }

    @Transactional
    public Page<ApplicationResponse> listApplications(ApplicationStatus status, Pageable pageable) {
        Page<Application> applications = status == null
                ? applicationRepository.findAllByOrderByCreatedAtDesc(pageable)
                : applicationRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        return applications.map(ApplicationResponse::from);
    }

    @Transactional
    public AdminAnalyticsResponse getAnalytics() {
        Map<String, Long> jobsByStatus = new LinkedHashMap<>();
        for (JobStatus status : JobStatus.values()) {
            jobsByStatus.put(status.name(), jobRepository.countByStatus(status));
        }
        Map<String, Long> applicationsByStatus = new LinkedHashMap<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            applicationsByStatus.put(status.name(), applicationRepository.countByStatus(status));
        }
        Map<String, Long> interviewsByStatus = new LinkedHashMap<>();
        for (InterviewStatus status : InterviewStatus.values()) {
            interviewsByStatus.put(status.name(), interviewRepository.countByStatus(status));
        }

        return new AdminAnalyticsResponse(
                userRepository.countByRole(RoleName.CANDIDATE),
                userRepository.countByRole(RoleName.RECRUITER),
                companyRepository.count(),
                companyRepository.countByVerified(true),
                jobsByStatus,
                applicationsByStatus,
                interviewsByStatus
        );
    }

    @Transactional
    public Page<AuditLogResponse> listAuditLogs(AuditAction action, Pageable pageable) {
        var page = action == null
                ? auditLogRepository.findAllByOrderByCreatedAtDesc(pageable)
                : auditLogRepository.findByActionOrderByCreatedAtDesc(action, pageable);
        return page.map(AuditLogResponse::from);
    }

    private String actorEmail(UUID userId) {
        return userRepository.findById(userId).map(User::getEmail).orElse(null);
    }

    private JobResponse toJobResponse(Job job) {
        var skills = jobSkillRepository.findByJobIdOrderByCreatedAtAsc(job.getId())
                .stream()
                .map(JobSkillResponse::from)
                .toList();
        return JobResponse.from(job, skills);
    }
}
