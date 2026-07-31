package com.ats.platform.application.service;

import com.ats.platform.application.entity.ApplicationStatus;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Defines the recruiter-driven pipeline: Applied -> Under Review -> Shortlisted ->
 * Interview -> Selected, with Rejected reachable from any non-terminal stage.
 * Selected/Rejected are terminal — no further status changes once reached.
 */
final class ApplicationTransitions {

    private static final Map<ApplicationStatus, Set<ApplicationStatus>> ALLOWED = new EnumMap<>(ApplicationStatus.class);

    static {
        ALLOWED.put(ApplicationStatus.APPLIED, EnumSet.of(
                ApplicationStatus.UNDER_REVIEW, ApplicationStatus.SHORTLISTED, ApplicationStatus.REJECTED));
        ALLOWED.put(ApplicationStatus.UNDER_REVIEW, EnumSet.of(
                ApplicationStatus.SHORTLISTED, ApplicationStatus.REJECTED));
        ALLOWED.put(ApplicationStatus.SHORTLISTED, EnumSet.of(
                ApplicationStatus.INTERVIEW, ApplicationStatus.REJECTED));
        ALLOWED.put(ApplicationStatus.INTERVIEW, EnumSet.of(
                ApplicationStatus.SELECTED, ApplicationStatus.REJECTED));
        ALLOWED.put(ApplicationStatus.SELECTED, EnumSet.noneOf(ApplicationStatus.class));
        ALLOWED.put(ApplicationStatus.REJECTED, EnumSet.noneOf(ApplicationStatus.class));
    }

    private ApplicationTransitions() {
    }

    static boolean isAllowed(ApplicationStatus from, ApplicationStatus to) {
        return ALLOWED.get(from).contains(to);
    }

    static boolean isTerminal(ApplicationStatus status) {
        return ALLOWED.get(status).isEmpty();
    }
}
