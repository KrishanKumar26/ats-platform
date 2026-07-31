package com.ats.platform.ai.impl;

import com.ats.platform.ai.AiService;
import com.ats.platform.ai.dto.AtsScoreResult;
import com.ats.platform.ai.dto.InterviewAnalysisResult;
import com.ats.platform.ai.dto.JobRequirements;
import com.ats.platform.ai.dto.ParsedResumeResult;
import com.ats.platform.ai.dto.SkillGapResult;
import com.ats.platform.skill.repository.SkillRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Deterministic, keyword/heuristic-driven implementation of {@link AiService}.
 * Matches resume text against the platform's known skill dictionary and applies
 * transparent, explainable scoring rules — no external AI/ML call is made. This
 * keeps the platform fully usable without an API key and gives every score a
 * traceable "why," per the PRD's requirement that AI output be explainable and
 * treated as decision support.
 */
@Service
@RequiredArgsConstructor
public class RuleBasedAiService implements AiService {

    private static final Pattern EXPERIENCE_YEARS_PATTERN =
            Pattern.compile("(\\d{1,2})\\+?\\s*(?:years|yrs)", Pattern.CASE_INSENSITIVE);

    private static final List<String> EDUCATION_KEYWORDS = List.of(
            "bachelor", "master", "b.tech", "b.e.", "m.tech", "m.e.", "mba", "phd", "ph.d",
            "university", "college", "degree", "diploma", "b.sc", "m.sc", "bca", "mca");

    private final ResumeTextExtractor textExtractor;
    private final SkillRepository skillRepository;

    @Override
    public ParsedResumeResult parseResume(byte[] fileBytes, String fileExtension) {
        String rawText = textExtractor.extract(fileBytes, fileExtension);
        List<String> lines = rawText.lines().map(String::strip).filter(line -> !line.isBlank()).toList();

        List<String> matchedSkills = matchKnownSkills(rawText);
        List<String> educationLines = lines.stream()
                .filter(line -> containsAny(line.toLowerCase(Locale.ROOT), EDUCATION_KEYWORDS))
                .distinct()
                .limit(10)
                .toList();

        Integer detectedYears = detectTotalExperienceYears(rawText);
        List<String> experienceLines = lines.stream()
                .filter(line -> EXPERIENCE_YEARS_PATTERN.matcher(line).find())
                .distinct()
                .limit(10)
                .toList();

        return new ParsedResumeResult(rawText, matchedSkills, educationLines, experienceLines, matchedSkills, detectedYears);
    }

    @Override
    public AtsScoreResult scoreResume(ParsedResumeResult parsedResume, JobRequirements jobRequirements) {
        Set<String> candidateSkillsLower = toLowerSet(parsedResume.skills());
        List<String> requiredSkills = orEmpty(jobRequirements.requiredSkills());
        List<String> optionalSkills = orEmpty(jobRequirements.optionalSkills());

        List<String> matchedRequired = requiredSkills.stream()
                .filter(skill -> candidateSkillsLower.contains(skill.toLowerCase(Locale.ROOT)))
                .toList();
        List<String> matchedOptional = optionalSkills.stream()
                .filter(skill -> candidateSkillsLower.contains(skill.toLowerCase(Locale.ROOT)))
                .toList();
        List<String> missingRequired = requiredSkills.stream()
                .filter(skill -> !candidateSkillsLower.contains(skill.toLowerCase(Locale.ROOT)))
                .toList();

        double requiredSkillScore = requiredSkills.isEmpty()
                ? 70.0
                : 70.0 * matchedRequired.size() / requiredSkills.size();
        double optionalSkillScore = optionalSkills.isEmpty()
                ? 15.0
                : 15.0 * matchedOptional.size() / optionalSkills.size();

        List<String> weaknesses = new ArrayList<>();
        double experienceScore = scoreExperienceFit(parsedResume.totalExperienceYearsDetected(), jobRequirements, weaknesses);

        int score = (int) Math.round(clamp(requiredSkillScore + optionalSkillScore + experienceScore, 0, 100));

        List<String> strengths = new ArrayList<>();
        if (!matchedRequired.isEmpty()) {
            strengths.add("Matches required skills: " + String.join(", ", matchedRequired));
        }
        if (!matchedOptional.isEmpty()) {
            strengths.add("Also matches preferred skills: " + String.join(", ", matchedOptional));
        }
        if (!missingRequired.isEmpty()) {
            weaknesses.add("Missing required skills: " + String.join(", ", missingRequired));
        }

        List<String> suggestions = buildSuggestions(missingRequired, score);

        return new AtsScoreResult(score, matchedRequired, matchedOptional, missingRequired, strengths, weaknesses, suggestions);
    }

    @Override
    public SkillGapResult analyzeSkillGap(ParsedResumeResult parsedResume, JobRequirements jobRequirements) {
        Set<String> candidateSkillsLower = toLowerSet(parsedResume.skills());
        List<String> requiredSkills = orEmpty(jobRequirements.requiredSkills());
        List<String> optionalSkills = orEmpty(jobRequirements.optionalSkills());

        List<String> matched = new ArrayList<>();
        List<String> missingRequired = new ArrayList<>();
        List<String> missingOptional = new ArrayList<>();

        for (String skill : requiredSkills) {
            if (candidateSkillsLower.contains(skill.toLowerCase(Locale.ROOT))) {
                matched.add(skill);
            } else {
                missingRequired.add(skill);
            }
        }
        for (String skill : optionalSkills) {
            if (candidateSkillsLower.contains(skill.toLowerCase(Locale.ROOT))) {
                matched.add(skill);
            } else {
                missingOptional.add(skill);
            }
        }

        double coverage = requiredSkills.isEmpty()
                ? 100.0
                : Math.round(1000.0 * (requiredSkills.size() - missingRequired.size()) / requiredSkills.size()) / 10.0;

        return new SkillGapResult(matched, missingRequired, missingOptional, coverage);
    }

    private List<String> matchKnownSkills(String rawText) {
        Set<String> matched = new LinkedHashSet<>();
        for (String skillName : skillRepository.findAll().stream().map(s -> s.getName()).toList()) {
            Pattern pattern = Pattern.compile("(?i)\\b" + Pattern.quote(skillName) + "\\b");
            Matcher matcher = pattern.matcher(rawText);
            if (matcher.find()) {
                matched.add(skillName);
            }
        }
        return List.copyOf(matched);
    }

    private Integer detectTotalExperienceYears(String rawText) {
        Matcher matcher = EXPERIENCE_YEARS_PATTERN.matcher(rawText);
        int max = -1;
        while (matcher.find()) {
            max = Math.max(max, Integer.parseInt(matcher.group(1)));
        }
        return max >= 0 ? max : null;
    }

    private double scoreExperienceFit(Integer detectedYears, JobRequirements job, List<String> weaknesses) {
        Integer min = job.minExperienceYears();
        Integer max = job.maxExperienceYears();

        if (min == null && max == null) {
            return 15.0;
        }
        if (detectedYears == null) {
            weaknesses.add("Could not detect total years of experience from the resume text");
            return 5.0;
        }
        boolean aboveMin = min == null || detectedYears >= min;
        boolean belowMax = max == null || detectedYears <= max;
        if (aboveMin && belowMax) {
            return 15.0;
        }
        if (min != null && detectedYears < min && (min - detectedYears) <= 1) {
            weaknesses.add("Experience is slightly below the job's minimum of " + min + " years");
            return 10.0;
        }
        if (max != null && detectedYears > max) {
            return 12.0;
        }
        weaknesses.add("Detected experience (" + detectedYears + " years) is below the job's minimum of " + min + " years");
        return 0.0;
    }

    private List<String> buildSuggestions(List<String> missingRequired, int score) {
        List<String> suggestions = new ArrayList<>();
        if (!missingRequired.isEmpty()) {
            suggestions.add("If you have experience with " + String.join(", ", missingRequired)
                    + ", make sure it is explicitly mentioned in your resume.");
        }
        if (score < 50) {
            suggestions.add("Tailor your resume's keywords more closely to this job's description to improve your ATS match.");
        }
        return suggestions;
    }

    private static final List<String> POSITIVE_KEYWORDS = List.of(
            "strong", "excellent", "great", "good", "confident", "clear", "impressive",
            "skilled", "articulate", "knowledgeable", "solid", "positive", "thorough");

    private static final List<String> NEGATIVE_KEYWORDS = List.of(
            "weak", "poor", "unclear", "struggled", "concern", "lacking", "hesitant",
            "confused", "inconsistent", "unprepared", "negative", "disorganized");

    @Override
    public InterviewAnalysisResult analyzeInterviewFeedback(List<String> feedbackComments, List<Integer> ratings) {
        List<String> comments = orEmpty(feedbackComments);
        List<Integer> nonNullRatings = orEmpty(ratings).stream().filter(r -> r != null).toList();

        Double averageRating = nonNullRatings.isEmpty()
                ? null
                : Math.round(nonNullRatings.stream().mapToInt(Integer::intValue).average().orElse(0) * 10) / 10.0;

        List<String> strengths = new ArrayList<>();
        List<String> concerns = new ArrayList<>();
        for (String comment : comments) {
            if (comment == null || comment.isBlank()) {
                continue;
            }
            String lower = comment.toLowerCase(Locale.ROOT);
            List<String> matchedPositive = POSITIVE_KEYWORDS.stream().filter(lower::contains).toList();
            List<String> matchedNegative = NEGATIVE_KEYWORDS.stream().filter(lower::contains).toList();
            if (!matchedPositive.isEmpty()) {
                strengths.add(comment.strip());
            }
            if (!matchedNegative.isEmpty()) {
                concerns.add(comment.strip());
            }
        }

        String recommendation = buildInterviewRecommendation(averageRating, strengths.size(), concerns.size());
        return new InterviewAnalysisResult(averageRating, strengths, concerns, recommendation);
    }

    private String buildInterviewRecommendation(Double averageRating, int strengthCount, int concernCount) {
        if (averageRating != null) {
            if (averageRating >= 4.0) {
                return "Strong interview performance — recommend proceeding to the next stage.";
            }
            if (averageRating >= 3.0) {
                return "Moderate interview performance — consider an additional interview round before deciding.";
            }
            return "Below-expectation interview performance based on submitted ratings.";
        }
        if (strengthCount > concernCount) {
            return "Feedback skews positive, though no ratings were submitted — confirm with the interview panel.";
        }
        if (concernCount > strengthCount) {
            return "Feedback raises some concerns, though no ratings were submitted — confirm with the interview panel.";
        }
        return "Not enough feedback has been submitted yet to form a recommendation.";
    }

    private static boolean containsAny(String haystack, List<String> needles) {
        return needles.stream().anyMatch(haystack::contains);
    }

    private static Set<String> toLowerSet(List<String> values) {
        Set<String> result = new LinkedHashSet<>();
        for (String value : values) {
            result.add(value.toLowerCase(Locale.ROOT));
        }
        return result;
    }

    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
