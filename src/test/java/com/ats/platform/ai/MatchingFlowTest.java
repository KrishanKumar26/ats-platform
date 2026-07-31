package com.ats.platform.ai;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MatchingFlowTest {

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

    private void createCompany(String recruiterToken, String companyName) throws Exception {
        mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s"}
                                """.formatted(companyName)))
                .andExpect(status().isCreated());
    }

    private String createAndPublishJob(String recruiterToken, String companyName, String title,
                                        String requiredSkill) throws Exception {
        createCompany(recruiterToken, companyName);
        return publishNewJob(recruiterToken, title, requiredSkill);
    }

    private String publishNewJob(String recruiterToken, String title, String requiredSkill) throws Exception {
        String jobBody = """
                {"title":"%s","description":"Great role","employmentType":"FULL_TIME",
                 "locationType":"REMOTE","location":"Remote","minExperienceYears":0,"maxExperienceYears":20,
                 "skills":[{"name":"%s","required":true}]}
                """.formatted(title, requiredSkill);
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

    private byte[] buildDocx(String text) throws IOException {
        try (XWPFDocument document = new XWPFDocument()) {
            XWPFParagraph paragraph = document.createParagraph();
            XWPFRun run = paragraph.createRun();
            run.setText(text);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.write(out);
            return out.toByteArray();
        }
    }

    private void uploadResume(String candidateToken, String text) throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", buildDocx(text));
        mockMvc.perform(multipart("/api/resumes")
                        .file(file)
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isCreated());
    }

    @Test
    void recommendationsRequireAResumeFirst() throws Exception {
        String candidateToken = registerAndGetToken("match-no-resume@example.com", "CANDIDATE");
        mockMvc.perform(get("/api/ai/recommendations/jobs").header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ranksJobsByMatchScoreForCandidate() throws Exception {
        String recruiterToken = registerAndGetToken("match-recruiter@example.com", "RECRUITER");
        String strongJobId = createAndPublishJob(recruiterToken, "Match Co A", "Kotlin Role Match Test", "Kotlin");
        publishNewJob(recruiterToken, "Rust Role Match Test", "Rust");

        String candidateToken = registerAndGetToken("match-candidate@example.com", "CANDIDATE");
        uploadResume(candidateToken, "Senior developer skilled in Kotlin with 6 years experience.");

        String response = mockMvc.perform(get("/api/ai/recommendations/jobs")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("limit", "5"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        var data = objectMapper.readTree(response).get("data");
        // The Kotlin-matching job must be ranked above the Rust job the candidate doesn't match.
        String topJobId = data.get(0).get("jobId").asText();
        org.junit.jupiter.api.Assertions.assertEquals(strongJobId, topJobId);
        org.junit.jupiter.api.Assertions.assertTrue(
                data.get(0).get("score").asInt() > data.get(data.size() - 1).get("score").asInt());
    }

    @Test
    void recruiterRanksCandidatesForOwnJob() throws Exception {
        String recruiterToken = registerAndGetToken("rank-recruiter@example.com", "RECRUITER");
        String jobId = createAndPublishJob(recruiterToken, "Rank Co", "Go Engineer Rank Test", "Go");

        String strongCandidateToken = registerAndGetToken("rank-strong@example.com", "CANDIDATE");
        uploadResume(strongCandidateToken, "Backend engineer with 4 years experience in Go.");

        String weakCandidateToken = registerAndGetToken("rank-weak@example.com", "CANDIDATE");
        uploadResume(weakCandidateToken, "Frontend developer skilled in CSS only.");

        String response = mockMvc.perform(get("/api/ai/recommendations/candidates")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("jobId", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].email", equalTo("rank-strong@example.com")))
                .andReturn().getResponse().getContentAsString();

        var data = objectMapper.readTree(response).get("data");
        org.junit.jupiter.api.Assertions.assertTrue(data.size() >= 2, "expected at least 2 ranked candidates");
    }

    @Test
    void recruiterCannotRankCandidatesForAnotherCompanysJob() throws Exception {
        String ownerToken = registerAndGetToken("rank-owner@example.com", "RECRUITER");
        String jobId = createAndPublishJob(ownerToken, "Owner Rank Co", "Owner Rank Job", "Java");

        String intruderToken = registerAndGetToken("rank-intruder@example.com", "RECRUITER");
        mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + intruderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Intruder Rank Co"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/ai/recommendations/candidates")
                        .header("Authorization", "Bearer " + intruderToken)
                        .param("jobId", jobId))
                .andExpect(status().isForbidden());
    }

    @Test
    void candidateCannotRankCandidatesAndRecruiterCannotGetJobRecommendations() throws Exception {
        String candidateToken = registerAndGetToken("cross-candidate@example.com", "CANDIDATE");
        String recruiterToken = registerAndGetToken("cross-recruiter@example.com", "RECRUITER");
        String jobId = createAndPublishJob(recruiterToken, "Cross Co", "Cross Job", "Java");

        mockMvc.perform(get("/api/ai/recommendations/candidates")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("jobId", jobId))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/ai/recommendations/jobs")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isForbidden());
    }
}
