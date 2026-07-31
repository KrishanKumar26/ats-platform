package com.ats.platform.application;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
class ApplicationFlowTest {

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

    private String createJob(String recruiterToken, String title, boolean publish) throws Exception {
        String jobBody = """
                {"title":"%s","description":"Great role","employmentType":"FULL_TIME",
                 "locationType":"REMOTE","location":"Remote","skills":[{"name":"Java","required":true}]}
                """.formatted(title);
        String createResponse = mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String jobId = objectMapper.readTree(createResponse).get("data").get("id").asText();
        if (publish) {
            mockMvc.perform(post("/api/jobs/" + jobId + "/publish")
                            .header("Authorization", "Bearer " + recruiterToken))
                    .andExpect(status().isOk());
        }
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

    private void uploadResume(String candidateToken) throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                buildDocx("Experienced Java developer with 5 years experience."));
        mockMvc.perform(multipart("/api/resumes")
                        .file(file)
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isCreated());
    }

    @Test
    void candidateAppliesAndTracksApplication() throws Exception {
        String recruiterToken = registerAndGetToken("app-recruiter@example.com", "RECRUITER");
        createCompany(recruiterToken, "App Co");
        String jobId = createJob(recruiterToken, "Backend Role App Test", true);

        String candidateToken = registerAndGetToken("app-candidate@example.com", "CANDIDATE");
        uploadResume(candidateToken);

        String applyBody = """
                {"jobId":"%s","coverNote":"I would love to work here"}
                """.formatted(jobId);
        String applyResponse = mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(applyBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status", equalTo("APPLIED")))
                .andExpect(jsonPath("$.data.atsScoreAtApply", equalTo(100)))
                .andReturn().getResponse().getContentAsString();
        String applicationId = objectMapper.readTree(applyResponse).get("data").get("id").asText();

        // Duplicate application is rejected.
        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(applyBody))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/applications/me").header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));

        mockMvc.perform(get("/api/applications").header("Authorization", "Bearer " + recruiterToken)
                        .param("jobId", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].candidateEmail", equalTo("app-candidate@example.com")));

        // Candidates cannot change application status even on their own application.
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"SHORTLISTED"}
                                """))
                .andExpect(status().isForbidden());

        // Invalid transition: cannot skip straight from APPLIED to SELECTED.
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"SELECTED"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"UNDER_REVIEW","note":"Looks promising"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", equalTo("UNDER_REVIEW")));

        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"SHORTLISTED"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INTERVIEW"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"SELECTED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", equalTo("SELECTED")));

        // Terminal state: no further transitions allowed.
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"REJECTED"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/applications/" + applicationId + "/history")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(5)))
                .andExpect(jsonPath("$.data[0].toStatus", equalTo("APPLIED")))
                .andExpect(jsonPath("$.data[4].toStatus", equalTo("SELECTED")));
    }

    @Test
    void cannotApplyToUnpublishedJob() throws Exception {
        String recruiterToken = registerAndGetToken("app-draft-recruiter@example.com", "RECRUITER");
        createCompany(recruiterToken, "Draft Co");
        String jobId = createJob(recruiterToken, "Draft Role", false);

        String candidateToken = registerAndGetToken("app-draft-candidate@example.com", "CANDIDATE");
        uploadResume(candidateToken);

        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s"}
                                """.formatted(jobId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void recruiterFromAnotherCompanyCannotViewOrManageApplication() throws Exception {
        String recruiterToken = registerAndGetToken("app-owner-recruiter@example.com", "RECRUITER");
        createCompany(recruiterToken, "Owner App Co");
        String jobId = createJob(recruiterToken, "Owner App Role", true);

        String candidateToken = registerAndGetToken("app-owner-candidate@example.com", "CANDIDATE");
        uploadResume(candidateToken);
        String applyResponse = mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s"}
                                """.formatted(jobId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String applicationId = objectMapper.readTree(applyResponse).get("data").get("id").asText();

        String intruderToken = registerAndGetToken("app-intruder-recruiter@example.com", "RECRUITER");
        createCompany(intruderToken, "Intruder App Co");

        mockMvc.perform(get("/api/applications/" + applicationId)
                        .header("Authorization", "Bearer " + intruderToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/applications").header("Authorization", "Bearer " + intruderToken)
                        .param("jobId", jobId))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + intruderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"UNDER_REVIEW"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void anotherCandidateCannotViewSomeoneElsesApplication() throws Exception {
        String recruiterToken = registerAndGetToken("app-privacy-recruiter@example.com", "RECRUITER");
        createCompany(recruiterToken, "Privacy Co");
        String jobId = createJob(recruiterToken, "Privacy Role", true);

        String ownerToken = registerAndGetToken("app-privacy-owner@example.com", "CANDIDATE");
        uploadResume(ownerToken);
        String applyResponse = mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s"}
                                """.formatted(jobId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String applicationId = objectMapper.readTree(applyResponse).get("data").get("id").asText();

        String otherToken = registerAndGetToken("app-privacy-other@example.com", "CANDIDATE");
        mockMvc.perform(get("/api/applications/" + applicationId)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
    }
}
