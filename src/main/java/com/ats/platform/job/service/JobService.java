package com.ats.platform.job.service;

import com.ats.platform.common.exception.BadRequestException;
import com.ats.platform.common.exception.ForbiddenException;
import com.ats.platform.common.exception.ResourceNotFoundException;
import com.ats.platform.job.dto.CreateJobRequest;
import com.ats.platform.job.dto.JobResponse;
import com.ats.platform.job.dto.JobSkillResponse;
import com.ats.platform.job.entity.EmploymentType;
import com.ats.platform.job.entity.Job;
import com.ats.platform.job.entity.JobSkill;
import com.ats.platform.job.entity.JobStatus;
import com.ats.platform.job.entity.LocationType;
import com.ats.platform.job.repository.JobRepository;
import com.ats.platform.job.repository.JobSkillRepository;
import com.ats.platform.recruiter.entity.RecruiterProfile;
import com.ats.platform.recruiter.service.RecruiterProfileService;
import com.ats.platform.skill.service.SkillService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class JobService {

    private final JobRepository jobRepository;
    private final JobSkillRepository jobSkillRepository;
    private final RecruiterProfileService recruiterProfileService;
    private final SkillService skillService;

    @Transactional
    public JobResponse create(UUID userId, CreateJobRequest request) {
        RecruiterProfile recruiter = recruiterProfileService.getOrCreateProfile(userId);
        if (recruiter.getCompany() == null) {
            throw new BadRequestException("You must create a company profile before posting jobs");
        }

        Job job = new Job();
        job.setCompany(recruiter.getCompany());
        job.setCreatedBy(recruiter);
        job.setStatus(JobStatus.DRAFT);
        applyFields(job, request);
        jobRepository.save(job);

        List<JobSkillResponse> skills = replaceSkills(job, request.skills());
        return JobResponse.from(job, skills);
    }

    @Transactional
    public JobResponse update(UUID userId, UUID jobId, CreateJobRequest request) {
        Job job = requireOwnedJob(userId, jobId);
        if (job.getStatus() == JobStatus.CLOSED) {
            throw new BadRequestException("A closed job cannot be edited");
        }
        applyFields(job, request);
        jobRepository.save(job);

        List<JobSkillResponse> skills = replaceSkills(job, request.skills());
        return JobResponse.from(job, skills);
    }

    @Transactional
    public JobResponse publish(UUID userId, UUID jobId) {
        Job job = requireOwnedJob(userId, jobId);
        if (job.getStatus() == JobStatus.CLOSED) {
            throw new BadRequestException("A closed job cannot be published");
        }
        job.setStatus(JobStatus.PUBLISHED);
        job.setPublishedAt(Instant.now());
        jobRepository.save(job);
        return toResponse(job);
    }

    @Transactional
    public JobResponse close(UUID userId, UUID jobId) {
        Job job = requireOwnedJob(userId, jobId);
        job.setStatus(JobStatus.CLOSED);
        job.setClosedAt(Instant.now());
        jobRepository.save(job);
        return toResponse(job);
    }

    @Transactional
    public void delete(UUID userId, UUID jobId) {
        Job job = requireOwnedJob(userId, jobId);
        if (job.getStatus() != JobStatus.DRAFT) {
            throw new BadRequestException("Only draft jobs can be deleted");
        }
        jobRepository.delete(job);
    }

    @Transactional
    public JobResponse getForViewer(UUID userId, UUID jobId) {
        return toResponse(getJobEntityForViewer(userId, jobId));
    }

    @Transactional
    public Job getJobEntityForViewer(UUID userId, UUID jobId) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found"));

        if (job.getStatus() != JobStatus.PUBLISHED && !isOwner(userId, job)) {
            throw new ResourceNotFoundException("Job not found");
        }
        return job;
    }

    @Transactional
    public List<JobSkillResponse> getSkillsForJob(UUID jobId) {
        return jobSkillRepository.findByJobIdOrderByCreatedAtAsc(jobId)
                .stream()
                .map(JobSkillResponse::from)
                .toList();
    }

    @Transactional
    public List<JobResponse> myJobs(UUID userId) {
        RecruiterProfile recruiter = recruiterProfileService.getOrCreateProfile(userId);
        if (recruiter.getCompany() == null) {
            return List.of();
        }
        return jobRepository.findByCompanyIdOrderByCreatedAtDesc(recruiter.getCompany().getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public Page<JobResponse> search(
            String keyword,
            String location,
            EmploymentType employmentType,
            LocationType locationType,
            Integer experienceYears,
            List<String> skills,
            Pageable pageable
    ) {
        var spec = JobSpecifications.matching(
                JobStatus.PUBLISHED, keyword, location, employmentType, locationType, experienceYears, skills);
        return jobRepository.findAll(spec, pageable).map(this::toResponse);
    }

    @Transactional
    public Job getOwnedJobEntity(UUID userId, UUID jobId) {
        return requireOwnedJob(userId, jobId);
    }

    private Job requireOwnedJob(UUID userId, UUID jobId) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found"));
        if (!isOwner(userId, job)) {
            throw new ForbiddenException("You do not have access to this job");
        }
        return job;
    }

    private boolean isOwner(UUID userId, Job job) {
        return recruiterProfileService.findProfile(userId)
                .map(RecruiterProfile::getCompany)
                .map(company -> company.getId().equals(job.getCompany().getId()))
                .orElse(false);
    }

    private void applyFields(Job job, CreateJobRequest request) {
        job.setTitle(request.title());
        job.setDescription(request.description());
        job.setEmploymentType(request.employmentType());
        job.setLocationType(request.locationType());
        job.setLocation(request.location());
        job.setMinExperienceYears(request.minExperienceYears());
        job.setMaxExperienceYears(request.maxExperienceYears());
        job.setEducationRequirement(request.educationRequirement());
    }

    private List<JobSkillResponse> replaceSkills(Job job, List<com.ats.platform.job.dto.JobSkillRequest> skillRequests) {
        jobSkillRepository.deleteByJobId(job.getId());
        if (skillRequests == null || skillRequests.isEmpty()) {
            return List.of();
        }
        return skillRequests.stream()
                .map(sr -> {
                    JobSkill jobSkill = new JobSkill();
                    jobSkill.setJob(job);
                    jobSkill.setSkill(skillService.findOrCreate(sr.name()));
                    jobSkill.setRequired(sr.requiredOrDefault());
                    jobSkillRepository.save(jobSkill);
                    return JobSkillResponse.from(jobSkill);
                })
                .toList();
    }

    private JobResponse toResponse(Job job) {
        List<JobSkillResponse> skills = jobSkillRepository.findByJobIdOrderByCreatedAtAsc(job.getId())
                .stream()
                .map(JobSkillResponse::from)
                .toList();
        return JobResponse.from(job, skills);
    }
}
