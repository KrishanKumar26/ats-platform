package com.ats.platform.interview;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InterviewFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String registerAndGetToken(String email, String role) throws Exception {
        String body = """
                {"email":"%s","password":"SuperSecret123","fullName":"Test User","role":"%s"}
                """.formatted(email, role);
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("data").get("accessToken").asText();
    }

    private void createCompany(String recruiterToken, String name) throws Exception {
        mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s"}
                                """.formatted(name)))
                .andExpect(status().isCreated());
    }

    private String createAndPublishJob(String recruiterToken, String title) throws Exception {
        String jobBody = """
                {"title":"%s","description":"Great role","employmentType":"FULL_TIME",
                 "locationType":"REMOTE","location":"Remote",
                 "skills":[{"name":"InterviewFlowTestSkill","required":true}]}
                """.formatted(title);
        String createResponse = mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String jobId = objectMapper.readTree(createResponse).get("data").get("id").asText();
        mockMvc.perform(post("/api/jobs/" + jobId + "/publish")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk());
        return jobId;
    }

    private void uploadDummyResume(String candidateToken) throws Exception {
        var file = new org.springframework.mock.web.MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "dummy".getBytes());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/resumes")
                        .file(file)
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isCreated());
    }

    private String apply(String candidateToken, String jobId) throws Exception {
        String response = mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s"}
                                """.formatted(jobId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("data").get("id").asText();
    }

    private void patchStatus(String recruiterToken, String applicationId, String status) throws Exception {
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"%s"}
                                """.formatted(status)))
                .andExpect(status().isOk());
    }

    private String scheduledAtJson() {
        return Instant.now().plus(2, ChronoUnit.DAYS).toString();
    }

    @Test
    void schedulingRequiresShortlistedApplication() throws Exception {
        String recruiterToken = registerAndGetToken("iv-early-recruiter@example.com", "RECRUITER");
        createCompany(recruiterToken, "Early Co");
        String jobId = createAndPublishJob(recruiterToken, "Early Role");

        String candidateToken = registerAndGetToken("iv-early-candidate@example.com", "CANDIDATE");
        uploadDummyResume(candidateToken);
        String applicationId = apply(candidateToken, jobId);

        String scheduleBody = """
                {"applicationId":"%s","scheduledAt":"%s","mode":"VIDEO","locationOrLink":"https://meet.example/abc"}
                """.formatted(applicationId, scheduledAtJson());
        mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fullInterviewLifecycleWithFeedbackAndAnalysis() throws Exception {
        String recruiterToken = registerAndGetToken("iv-recruiter@example.com", "RECRUITER");
        createCompany(recruiterToken, "Interview Co");
        String jobId = createAndPublishJob(recruiterToken, "Interview Role");

        String candidateToken = registerAndGetToken("iv-candidate@example.com", "CANDIDATE");
        uploadDummyResume(candidateToken);
        String applicationId = apply(candidateToken, jobId);

        patchStatus(recruiterToken, applicationId, "UNDER_REVIEW");
        patchStatus(recruiterToken, applicationId, "SHORTLISTED");

        String scheduleBody = """
                {"applicationId":"%s","scheduledAt":"%s","mode":"VIDEO",
                 "locationOrLink":"https://meet.example/xyz","interviewerName":"Jane Panel",
                 "notes":"Internal prep notes"}
                """.formatted(applicationId, scheduledAtJson());
        String scheduleResponse = mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status", equalTo("SCHEDULED")))
                .andExpect(jsonPath("$.data.notes", equalTo("Internal prep notes")))
                .andReturn().getResponse().getContentAsString();
        String interviewId = objectMapper.readTree(scheduleResponse).get("data").get("id").asText();

        // Application must have auto-advanced to INTERVIEW.
        mockMvc.perform(get("/api/applications/" + applicationId)
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", equalTo("INTERVIEW")));

        // Candidate can see the interview but never the internal prep notes.
        mockMvc.perform(get("/api/interviews/application/" + applicationId)
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].notes", nullValue()));

        mockMvc.perform(get("/api/interviews/" + interviewId)
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notes", equalTo("Internal prep notes")));

        // Candidate submits interview-experience feedback.
        mockMvc.perform(post("/api/interviews/" + interviewId + "/feedback")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"comments":"The interviewers were great and the process was clear."}
                                """))
                .andExpect(status().isCreated());

        // Recruiter submits an evaluation.
        mockMvc.perform(post("/api/interviews/" + interviewId + "/feedback")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rating":5,"comments":"Excellent, confident, and very skilled candidate."}
                                """))
                .andExpect(status().isCreated());

        // Recruiter sees both feedback entries; candidate only sees their own.
        mockMvc.perform(get("/api/interviews/" + interviewId + "/feedback")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));
        mockMvc.perform(get("/api/interviews/" + interviewId + "/feedback")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));

        // AI analysis only considers recruiter feedback and reflects the strong rating.
        mockMvc.perform(get("/api/ai/interviews/" + interviewId + "/analysis")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.averageRating", equalTo(5.0)))
                .andExpect(jsonPath("$.data.recommendation").value(org.hamcrest.Matchers.containsString("Strong")));

        // Complete the interview, then verify it's now immutable.
        mockMvc.perform(patch("/api/interviews/" + interviewId + "/complete")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", equalTo("COMPLETED")));

        mockMvc.perform(patch("/api/interviews/" + interviewId + "/cancel")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void candidateCannotScheduleOrManageInterviews() throws Exception {
        String recruiterToken = registerAndGetToken("iv-perm-recruiter@example.com", "RECRUITER");
        createCompany(recruiterToken, "Perm Co");
        String jobId = createAndPublishJob(recruiterToken, "Perm Role");

        String candidateToken = registerAndGetToken("iv-perm-candidate@example.com", "CANDIDATE");
        uploadDummyResume(candidateToken);
        String applicationId = apply(candidateToken, jobId);

        String scheduleBody = """
                {"applicationId":"%s","scheduledAt":"%s","mode":"PHONE"}
                """.formatted(applicationId, scheduledAtJson());
        mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleBody))
                .andExpect(status().isForbidden());
    }

    @Test
    void recruiterFromAnotherCompanyCannotAccessInterview() throws Exception {
        String recruiterToken = registerAndGetToken("iv-owner-recruiter@example.com", "RECRUITER");
        createCompany(recruiterToken, "Owner IV Co");
        String jobId = createAndPublishJob(recruiterToken, "Owner IV Role");

        String candidateToken = registerAndGetToken("iv-owner-candidate@example.com", "CANDIDATE");
        uploadDummyResume(candidateToken);
        String applicationId = apply(candidateToken, jobId);
        patchStatus(recruiterToken, applicationId, "UNDER_REVIEW");
        patchStatus(recruiterToken, applicationId, "SHORTLISTED");

        String scheduleBody = """
                {"applicationId":"%s","scheduledAt":"%s","mode":"ONSITE","locationOrLink":"HQ"}
                """.formatted(applicationId, scheduledAtJson());
        String scheduleResponse = mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String interviewId = objectMapper.readTree(scheduleResponse).get("data").get("id").asText();

        String intruderToken = registerAndGetToken("iv-intruder-recruiter@example.com", "RECRUITER");
        createCompany(intruderToken, "Intruder IV Co");

        mockMvc.perform(get("/api/interviews/" + interviewId)
                        .header("Authorization", "Bearer " + intruderToken))
                .andExpect(status().isForbidden());
    }
}
