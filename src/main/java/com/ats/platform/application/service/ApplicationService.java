package com.ats.platform.application.service;

import com.ats.platform.ai.AiService;
import com.ats.platform.ai.dto.JobRequirements;
import com.ats.platform.ai.dto.ParsedResumeResult;
import com.ats.platform.ai.entity.ResumeAnalysis;
import com.ats.platform.ai.repository.ResumeAnalysisRepository;
import com.ats.platform.application.dto.ApplicationResponse;
import com.ats.platform.application.dto.ApplicationStatusHistoryResponse;
import com.ats.platform.application.dto.ApplyRequest;
import com.ats.platform.application.dto.UpdateApplicationStatusRequest;
import com.ats.platform.application.entity.Application;
import com.ats.platform.application.entity.ApplicationStatus;
import com.ats.platform.application.entity.ApplicationStatusHistory;
import com.ats.platform.application.repository.ApplicationRepository;
import com.ats.platform.application.repository.ApplicationStatusHistoryRepository;
import com.ats.platform.candidate.entity.CandidateProfile;
import com.ats.platform.candidate.service.CandidateProfileService;
import com.ats.platform.common.exception.BadRequestException;
import com.ats.platform.common.exception.ConflictException;
import com.ats.platform.common.exception.ForbiddenException;
import com.ats.platform.common.exception.ResourceNotFoundException;
import com.ats.platform.job.entity.Job;
import com.ats.platform.job.entity.JobStatus;
import com.ats.platform.job.service.JobService;
import com.ats.platform.recruiter.entity.RecruiterProfile;
import com.ats.platform.recruiter.service.RecruiterProfileService;
import com.ats.platform.resume.entity.Resume;
import com.ats.platform.resume.repository.ResumeRepository;
import com.ats.platform.user.entity.User;
import com.ats.platform.user.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;
    private final CandidateProfileService candidateProfileService;
    private final RecruiterProfileService recruiterProfileService;
    private final ResumeRepository resumeRepository;
    private final UserRepository userRepository;
    private final JobService jobService;
    private final AiService aiService;
    private final ResumeAnalysisRepository resumeAnalysisRepository;

    @Transactional
    public ApplicationResponse apply(UUID userId, ApplyRequest request) {
        CandidateProfile profile = candidateProfileService.getOrCreateProfile(userId);
        Job job = jobService.getJobEntityForViewer(userId, request.jobId());
        if (job.getStatus() != JobStatus.PUBLISHED) {
            throw new BadRequestException("This job is not currently accepting applications");
        }
        if (applicationRepository.existsByJobIdAndCandidateProfileId(job.getId(), profile.getId())) {
            throw new ConflictException("You have already applied to this job");
        }

        Resume resume = resolveResume(profile, request.resumeId());

        Application application = new Application();
        application.setJob(job);
        application.setCandidateProfile(profile);
        application.setResume(resume);
        application.setCoverNote(request.coverNote());
        application.setStatus(ApplicationStatus.APPLIED);
        application.setAtsScoreAtApply(computeAtsScoreSnapshot(job, resume));
        applicationRepository.save(application);

        recordHistory(application, null, ApplicationStatus.APPLIED, userId, null);

        return ApplicationResponse.from(application);
    }

    @Transactional
    public List<ApplicationResponse> listMine(UUID userId) {
        CandidateProfile profile = candidateProfileService.getOrCreateProfile(userId);
        return applicationRepository.findByCandidateProfileIdOrderByCreatedAtDesc(profile.getId())
                .stream()
                .map(ApplicationResponse::from)
                .toList();
    }

    @Transactional
    public List<ApplicationResponse> listForJob(UUID userId, UUID jobId, ApplicationStatus statusFilter) {
        jobService.getOwnedJobEntity(userId, jobId);
        List<Application> applications = statusFilter == null
                ? applicationRepository.findByJobIdOrderByCreatedAtDesc(jobId)
                : applicationRepository.findByJobIdAndStatusOrderByCreatedAtDesc(jobId, statusFilter);
        return applications.stream().map(ApplicationResponse::from).toList();
    }

    @Transactional
    public ApplicationResponse getById(UUID userId, UUID applicationId) {
        return ApplicationResponse.from(requireAccessibleApplication(userId, applicationId));
    }

    @Transactional
    public List<ApplicationStatusHistoryResponse> getHistory(UUID userId, UUID applicationId) {
        Application application = requireAccessibleApplication(userId, applicationId);
        return historyRepository.findByApplicationIdOrderByCreatedAtAsc(application.getId())
                .stream()
                .map(ApplicationStatusHistoryResponse::from)
                .toList();
    }

    /**
     * Used when a recruiter schedules an interview: the application must already be
     * SHORTLISTED (and is auto-advanced to INTERVIEW) or already at the INTERVIEW
     * stage for a follow-up interview. Keeps interview scheduling and the
     * application pipeline from drifting out of sync with each other.
     */
    @Transactional
    public Application prepareForInterviewScheduling(UUID userId, UUID applicationId) {
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        jobService.getOwnedJobEntity(userId, application.getJob().getId());

        if (application.getStatus() == ApplicationStatus.SHORTLISTED) {
            application.setStatus(ApplicationStatus.INTERVIEW);
            applicationRepository.save(application);
            recordHistory(application, ApplicationStatus.SHORTLISTED, ApplicationStatus.INTERVIEW, userId,
                    "Interview scheduled");
        } else if (application.getStatus() != ApplicationStatus.INTERVIEW) {
            throw new BadRequestException(
                    "Shortlist this candidate before scheduling an interview (current status: " + application.getStatus() + ")");
        }
        return application;
    }

    @Transactional
    public Application requireAccessibleApplicationEntity(UUID userId, UUID applicationId) {
        return requireAccessibleApplication(userId, applicationId);
    }

    @Transactional
    public ApplicationResponse updateStatus(UUID userId, UUID applicationId, UpdateApplicationStatusRequest request) {
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        jobService.getOwnedJobEntity(userId, application.getJob().getId());

        ApplicationStatus from = application.getStatus();
        ApplicationStatus to = request.status();

        if (ApplicationTransitions.isTerminal(from)) {
            throw new BadRequestException("This application is already in a final state (" + from + ") and cannot be changed");
        }
        if (!ApplicationTransitions.isAllowed(from, to)) {
            throw new BadRequestException("Cannot move an application from " + from + " to " + to);
        }

        application.setStatus(to);
        applicationRepository.save(application);
        recordHistory(application, from, to, userId, request.note());

        return ApplicationResponse.from(application);
    }

    private Application requireAccessibleApplication(UUID userId, UUID applicationId) {
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        boolean isCandidateOwner = application.getCandidateProfile().getUser().getId().equals(userId);
        boolean isRecruiterOwner = recruiterProfileService.findProfile(userId)
                .map(RecruiterProfile::getCompany)
                .map(company -> company.getId().equals(application.getJob().getCompany().getId()))
                .orElse(false);

        if (!isCandidateOwner && !isRecruiterOwner) {
            throw new ForbiddenException("You do not have access to this application");
        }
        return application;
    }

    private Resume resolveResume(CandidateProfile profile, UUID requestedResumeId) {
        if (requestedResumeId == null) {
            return resumeRepository.findByCandidateProfileIdAndPrimaryTrue(profile.getId())
                    .orElseThrow(() -> new BadRequestException("Upload a resume before applying"));
        }
        Resume resume = resumeRepository.findById(requestedResumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
        if (!resume.getCandidateProfile().getId().equals(profile.getId())) {
            throw new ForbiddenException("You do not have access to this resume");
        }
        return resume;
    }

    private Integer computeAtsScoreSnapshot(Job job, Resume resume) {
        try {
            ResumeAnalysis analysis = resumeAnalysisRepository.findByResumeId(resume.getId()).orElse(null);
            if (analysis == null) {
                return null;
            }
            ParsedResumeResult parsed = new ParsedResumeResult(
                    analysis.getRawText(), analysis.getSkills(), analysis.getEducationLines(),
                    analysis.getExperienceLines(), analysis.getSkills(), analysis.getTotalExperienceYearsDetected());

            List<String> requiredSkills = jobService.getSkillsForJob(job.getId()).stream()
                    .filter(s -> s.required()).map(s -> s.name()).toList();
            List<String> optionalSkills = jobService.getSkillsForJob(job.getId()).stream()
                    .filter(s -> !s.required()).map(s -> s.name()).toList();
            JobRequirements requirements = new JobRequirements(
                    job.getTitle(), job.getDescription(), requiredSkills, optionalSkills,
                    job.getMinExperienceYears(), job.getMaxExperienceYears(), job.getEducationRequirement());

            return aiService.scoreResume(parsed, requirements).score();
        } catch (Exception e) {
            return null;
        }
    }

    private void recordHistory(Application application, ApplicationStatus from, ApplicationStatus to, UUID userId, String note) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.setApplication(application);
        history.setFromStatus(from);
        history.setToStatus(to);
        history.setChangedBy(user);
        history.setNote(note);
        historyRepository.save(history);
    }
}
