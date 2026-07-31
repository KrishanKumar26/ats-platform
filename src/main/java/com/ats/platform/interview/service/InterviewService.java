package com.ats.platform.interview.service;

import com.ats.platform.ai.AiService;
import com.ats.platform.ai.dto.InterviewAnalysisResult;
import com.ats.platform.application.entity.Application;
import com.ats.platform.application.service.ApplicationService;
import com.ats.platform.candidate.service.CandidateProfileService;
import com.ats.platform.common.exception.BadRequestException;
import com.ats.platform.common.exception.ForbiddenException;
import com.ats.platform.common.exception.ResourceNotFoundException;
import com.ats.platform.interview.dto.InterviewFeedbackResponse;
import com.ats.platform.interview.dto.InterviewResponse;
import com.ats.platform.interview.dto.RescheduleInterviewRequest;
import com.ats.platform.interview.dto.ScheduleInterviewRequest;
import com.ats.platform.interview.dto.SubmitFeedbackRequest;
import com.ats.platform.interview.entity.Interview;
import com.ats.platform.interview.entity.InterviewFeedback;
import com.ats.platform.interview.entity.InterviewStatus;
import com.ats.platform.interview.repository.InterviewFeedbackRepository;
import com.ats.platform.interview.repository.InterviewRepository;
import com.ats.platform.recruiter.service.RecruiterProfileService;
import com.ats.platform.user.entity.User;
import com.ats.platform.user.entity.RoleName;
import com.ats.platform.user.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InterviewService {

    private final InterviewRepository interviewRepository;
    private final InterviewFeedbackRepository feedbackRepository;
    private final ApplicationService applicationService;
    private final RecruiterProfileService recruiterProfileService;
    private final CandidateProfileService candidateProfileService;
    private final UserRepository userRepository;
    private final AiService aiService;

    @Transactional
    public InterviewResponse schedule(UUID userId, ScheduleInterviewRequest request) {
        Application application = applicationService.prepareForInterviewScheduling(userId, request.applicationId());
        var recruiter = recruiterProfileService.getOrCreateProfile(userId);

        Interview interview = new Interview();
        interview.setApplication(application);
        interview.setScheduledBy(recruiter);
        interview.setScheduledAt(request.scheduledAt());
        interview.setDurationMinutes(request.durationMinutes() != null ? request.durationMinutes() : 30);
        interview.setMode(request.mode());
        interview.setLocationOrLink(request.locationOrLink());
        interview.setInterviewerName(request.interviewerName());
        interview.setNotes(request.notes());
        interviewRepository.save(interview);

        return InterviewResponse.from(interview, true);
    }

    @Transactional
    public InterviewResponse reschedule(UUID userId, UUID interviewId, RescheduleInterviewRequest request) {
        Interview interview = requireRecruiterOwnedInterview(userId, interviewId);
        requireNotTerminal(interview);
        interview.setScheduledAt(request.scheduledAt());
        if (request.durationMinutes() != null) {
            interview.setDurationMinutes(request.durationMinutes());
        }
        interviewRepository.save(interview);
        return InterviewResponse.from(interview, true);
    }

    @Transactional
    public InterviewResponse cancel(UUID userId, UUID interviewId) {
        Interview interview = requireRecruiterOwnedInterview(userId, interviewId);
        requireNotTerminal(interview);
        interview.setStatus(InterviewStatus.CANCELLED);
        interviewRepository.save(interview);
        return InterviewResponse.from(interview, true);
    }

    @Transactional
    public InterviewResponse complete(UUID userId, UUID interviewId) {
        Interview interview = requireRecruiterOwnedInterview(userId, interviewId);
        requireNotTerminal(interview);
        interview.setStatus(InterviewStatus.COMPLETED);
        interviewRepository.save(interview);
        return InterviewResponse.from(interview, true);
    }

    @Transactional
    public InterviewResponse getById(UUID userId, UUID interviewId) {
        Interview interview = requireAccessibleInterview(userId, interviewId);
        return InterviewResponse.from(interview, isRecruiterFor(userId, interview));
    }

    @Transactional
    public List<InterviewResponse> listForApplication(UUID userId, UUID applicationId) {
        applicationService.requireAccessibleApplicationEntity(userId, applicationId);
        boolean includeNotes = recruiterProfileService.findProfile(userId).isPresent();
        return interviewRepository.findByApplicationIdOrderByScheduledAtDesc(applicationId)
                .stream()
                .map(i -> InterviewResponse.from(i, includeNotes))
                .toList();
    }

    @Transactional
    public List<InterviewResponse> listMine(UUID userId) {
        UUID candidateProfileId = candidateProfileService.getOrCreateProfile(userId).getId();
        return interviewRepository.findAllForCandidate(candidateProfileId)
                .stream()
                .map(i -> InterviewResponse.from(i, false))
                .toList();
    }

    @Transactional
    public InterviewFeedbackResponse submitFeedback(UUID userId, UUID interviewId, SubmitFeedbackRequest request) {
        Interview interview = requireAccessibleInterview(userId, interviewId);
        User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));

        InterviewFeedback feedback = new InterviewFeedback();
        feedback.setInterview(interview);
        feedback.setSubmittedBy(user);
        feedback.setRating(request.rating());
        feedback.setComments(request.comments());
        feedbackRepository.save(feedback);

        return InterviewFeedbackResponse.from(feedback);
    }

    @Transactional
    public List<InterviewFeedbackResponse> listFeedback(UUID userId, UUID interviewId) {
        Interview interview = requireAccessibleInterview(userId, interviewId);
        List<InterviewFeedback> feedback = isRecruiterFor(userId, interview)
                ? feedbackRepository.findByInterviewIdOrderByCreatedAtAsc(interviewId)
                : feedbackRepository.findByInterviewIdAndSubmittedById(interviewId, userId);
        return feedback.stream().map(InterviewFeedbackResponse::from).toList();
    }

    @Transactional
    public InterviewAnalysisResult analyzeFeedback(UUID userId, UUID interviewId) {
        Interview interview = requireRecruiterOwnedInterview(userId, interviewId);
        List<InterviewFeedback> recruiterFeedback = feedbackRepository.findByInterviewIdOrderByCreatedAtAsc(interviewId)
                .stream()
                .filter(f -> f.getSubmittedBy().getRole() == RoleName.RECRUITER)
                .toList();

        if (recruiterFeedback.isEmpty()) {
            throw new BadRequestException("No recruiter feedback has been submitted for this interview yet");
        }

        List<String> comments = recruiterFeedback.stream().map(InterviewFeedback::getComments).toList();
        List<Integer> ratings = recruiterFeedback.stream().map(InterviewFeedback::getRating).toList();
        return aiService.analyzeInterviewFeedback(comments, ratings);
    }

    private Interview requireRecruiterOwnedInterview(UUID userId, UUID interviewId) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        if (!isRecruiterFor(userId, interview)) {
            throw new ForbiddenException("You do not have access to this interview");
        }
        return interview;
    }

    private Interview requireAccessibleInterview(UUID userId, UUID interviewId) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        boolean isCandidateOwner = interview.getApplication().getCandidateProfile().getUser().getId().equals(userId);
        if (!isCandidateOwner && !isRecruiterFor(userId, interview)) {
            throw new ForbiddenException("You do not have access to this interview");
        }
        return interview;
    }

    private boolean isRecruiterFor(UUID userId, Interview interview) {
        return recruiterProfileService.findProfile(userId)
                .map(r -> r.getCompany())
                .map(company -> company.getId().equals(interview.getApplication().getJob().getCompany().getId()))
                .orElse(false);
    }

    private void requireNotTerminal(Interview interview) {
        if (interview.getStatus() != InterviewStatus.SCHEDULED) {
            throw new BadRequestException("This interview is already " + interview.getStatus().name().toLowerCase() + " and cannot be modified");
        }
    }
}
