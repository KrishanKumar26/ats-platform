package com.ats.platform.ai;

import com.ats.platform.ai.dto.AtsScoreResult;
import com.ats.platform.ai.dto.InterviewAnalysisResult;
import com.ats.platform.ai.dto.JobRequirements;
import com.ats.platform.ai.dto.ParsedResumeResult;
import com.ats.platform.ai.dto.SkillGapResult;
import java.util.List;

/**
 * Single seam between the platform and its AI capabilities (resume parsing, ATS
 * scoring, skill-gap analysis). The default implementation is deterministic and
 * rule-based so the platform is fully functional with no external AI/ML provider;
 * swap in an LLM/ML-backed implementation later by providing another bean of this
 * type — no caller needs to change.
 */
public interface AiService {

    ParsedResumeResult parseResume(byte[] fileBytes, String fileExtension);

    AtsScoreResult scoreResume(ParsedResumeResult parsedResume, JobRequirements jobRequirements);

    SkillGapResult analyzeSkillGap(ParsedResumeResult parsedResume, JobRequirements jobRequirements);

    InterviewAnalysisResult analyzeInterviewFeedback(List<String> feedbackComments, List<Integer> ratings);
}
