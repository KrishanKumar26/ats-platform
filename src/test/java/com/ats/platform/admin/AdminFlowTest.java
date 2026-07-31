package com.ats.platform.admin;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class AdminFlowTest {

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

    private String adminToken() throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.local","password":"TestAdminPass123"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("data").get("accessToken").asText();
    }

    @Test
    void nonAdminCannotAccessAdminEndpoints() throws Exception {
        String candidateToken = registerAndGetToken("admin-blocked-candidate@example.com", "CANDIDATE");
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        String recruiterToken = registerAndGetToken("admin-blocked-recruiter@example.com", "RECRUITER");
        mockMvc.perform(get("/api/admin/analytics").header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanDeactivateAUserAndBlockTheirLogin() throws Exception {
        String admin = adminToken();
        registerAndGetToken("admin-deactivate-target@example.com", "CANDIDATE");

        String usersResponse = mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + admin)
                        .param("role", "CANDIDATE"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var content = objectMapper.readTree(usersResponse).get("data").get("content");
        String targetUserId = null;
        for (var node : content) {
            if (node.get("email").asText().equals("admin-deactivate-target@example.com")) {
                targetUserId = node.get("id").asText();
            }
        }
        org.junit.jupiter.api.Assertions.assertNotNull(targetUserId, "target user should appear in admin listing");

        mockMvc.perform(patch("/api/admin/users/" + targetUserId + "/status")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", equalTo("INACTIVE")));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin-deactivate-target@example.com","password":"SuperSecret123"}
                                """))
                .andExpect(status().isUnauthorized());

        // The status change itself should be recorded in the audit trail.
        mockMvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", "Bearer " + admin)
                        .param("action", "USER_STATUS_CHANGED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].action", equalTo("USER_STATUS_CHANGED")))
                .andExpect(jsonPath("$.data.content[0].targetId", equalTo(targetUserId)));
    }

    @Test
    void adminCannotChangeOwnStatus() throws Exception {
        String admin = adminToken();
        String meResponse = mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String adminId = objectMapper.readTree(meResponse).get("data").get("id").asText();

        mockMvc.perform(patch("/api/admin/users/" + adminId + "/status")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"SUSPENDED"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminVerifiesCompanyAndModeratesJobs() throws Exception {
        String admin = adminToken();
        String recruiterToken = registerAndGetToken("admin-mod-recruiter@example.com", "RECRUITER");

        String companyResponse = mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Admin Mod Co"}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String companyId = objectMapper.readTree(companyResponse).get("data").get("id").asText();

        mockMvc.perform(get("/api/admin/companies")
                        .header("Authorization", "Bearer " + admin)
                        .param("verified", "false"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/admin/companies/" + companyId + "/verify")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verified", equalTo(true)));

        String jobBody = """
                {"title":"Admin Mod Role","description":"desc","employmentType":"FULL_TIME",
                 "locationType":"REMOTE","location":"Remote"}
                """;
        String jobResponse = mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String jobId = objectMapper.readTree(jobResponse).get("data").get("id").asText();
        mockMvc.perform(post("/api/jobs/" + jobId + "/publish")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/admin/jobs/" + jobId + "/close")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", equalTo("CLOSED")));

        mockMvc.perform(delete("/api/admin/jobs/" + jobId)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/jobs/" + jobId)
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminSeesApplicationsAndAnalytics() throws Exception {
        String admin = adminToken();
        String recruiterToken = registerAndGetToken("admin-analytics-recruiter@example.com", "RECRUITER");
        mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Analytics Co"}
                                """))
                .andExpect(status().isCreated());
        String jobResponse = mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Analytics Role","description":"desc","employmentType":"FULL_TIME",
                                 "locationType":"REMOTE","location":"Remote"}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String jobId = objectMapper.readTree(jobResponse).get("data").get("id").asText();
        mockMvc.perform(post("/api/jobs/" + jobId + "/publish")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk());

        String candidateToken = registerAndGetToken("admin-analytics-candidate@example.com", "CANDIDATE");
        var file = new org.springframework.mock.web.MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "dummy".getBytes());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/resumes")
                        .file(file)
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s"}
                                """.formatted(jobId)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/admin/applications")
                        .header("Authorization", "Bearer " + admin)
                        .param("status", "APPLIED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].status", equalTo("APPLIED")));

        mockMvc.perform(get("/api/admin/analytics").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCandidates", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.totalRecruiters", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.applicationsByStatus.APPLIED", greaterThanOrEqualTo(1)));
    }
}
