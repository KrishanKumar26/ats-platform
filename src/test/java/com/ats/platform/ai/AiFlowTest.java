package com.ats.platform.ai;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AiFlowTest {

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

    private String createAndPublishJob(String recruiterToken, String companyName, String requiredSkill,
                                        String optionalSkill, int minYears, int maxYears) throws Exception {
        mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s"}
                                """.formatted(companyName)))
                .andExpect(status().isCreated());

        String jobBody = """
                {"title":"AI Scoring Test Role","description":"Great role","employmentType":"FULL_TIME",
                 "locationType":"REMOTE","location":"Remote","minExperienceYears":%d,"maxExperienceYears":%d,
                 "skills":[{"name":"%s","required":true},{"name":"%s","required":false}]}
                """.formatted(minYears, maxYears, requiredSkill, optionalSkill);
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

    @Test
    void parsesResumeAndScoresAgainstJob() throws Exception {
        String candidateToken = registerAndGetToken("ai-candidate@example.com", "CANDIDATE");
        String recruiterToken = registerAndGetToken("ai-recruiter@example.com", "RECRUITER");
        String jobId = createAndPublishJob(recruiterToken, "AI Test Co", "Java", "Spring Boot", 2, 8);

        byte[] docxBytes = buildDocx("Experienced software engineer with 5 years experience. "
                + "Skilled in Java, Spring Boot, and SQL. Bachelor of Science in Computer Science.");
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", docxBytes);

        String uploadResponse = mockMvc.perform(multipart("/api/resumes")
                        .file(file)
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String resumeId = objectMapper.readTree(uploadResponse).get("data").get("id").asText();

        mockMvc.perform(get("/api/ai/resumes/" + resumeId + "/analysis")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skills", hasItem("Java")))
                .andExpect(jsonPath("$.data.skills", hasItem("Spring Boot")))
                .andExpect(jsonPath("$.data.totalExperienceYearsDetected", equalTo(5)));

        mockMvc.perform(get("/api/ai/ats-score")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("resumeId", resumeId)
                        .param("jobId", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.score", equalTo(100)))
                .andExpect(jsonPath("$.data.matchedRequiredSkills", hasItem("Java")))
                .andExpect(jsonPath("$.data.missingRequiredSkills", hasSize(0)));

        mockMvc.perform(get("/api/ai/skill-gap")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("resumeId", resumeId)
                        .param("jobId", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.coveragePercentage", equalTo(100.0)))
                .andExpect(jsonPath("$.data.missingRequiredSkills", hasSize(0)));
    }

    @Test
    void identifiesMissingRequiredSkill() throws Exception {
        String candidateToken = registerAndGetToken("ai-gap-candidate@example.com", "CANDIDATE");
        String recruiterToken = registerAndGetToken("ai-gap-recruiter@example.com", "RECRUITER");
        String jobId = createAndPublishJob(recruiterToken, "Gap Test Co", "Kubernetes", "Docker", 0, 20);

        byte[] docxBytes = buildDocx("Backend developer with 3 years experience in Java only.");
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", docxBytes);

        String uploadResponse = mockMvc.perform(multipart("/api/resumes")
                        .file(file)
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String resumeId = objectMapper.readTree(uploadResponse).get("data").get("id").asText();

        mockMvc.perform(get("/api/ai/skill-gap")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("resumeId", resumeId)
                        .param("jobId", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.missingRequiredSkills", hasItem("Kubernetes")))
                .andExpect(jsonPath("$.data.coveragePercentage", equalTo(0.0)));
    }

    @Test
    void candidateCannotViewAnotherCandidatesAnalysis() throws Exception {
        String ownerToken = registerAndGetToken("ai-owner@example.com", "CANDIDATE");
        String otherToken = registerAndGetToken("ai-other@example.com", "CANDIDATE");

        byte[] docxBytes = buildDocx("Java developer.");
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", docxBytes);
        String uploadResponse = mockMvc.perform(multipart("/api/resumes")
                        .file(file)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String resumeId = objectMapper.readTree(uploadResponse).get("data").get("id").asText();

        mockMvc.perform(get("/api/ai/resumes/" + resumeId + "/analysis")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
    }
}
