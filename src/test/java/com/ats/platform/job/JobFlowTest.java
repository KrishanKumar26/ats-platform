package com.ats.platform.job;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
class JobFlowTest {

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

    private String createCompany(String recruiterToken, String name) throws Exception {
        String createBody = """
                {"name":"%s"}
                """.formatted(name);
        String response = mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("data").get("id").asText();
    }

    private String jobBody(String title, String location, String employmentType) {
        return """
                {"title":"%s","description":"We need a great engineer","employmentType":"%s",
                 "locationType":"REMOTE","location":"%s","minExperienceYears":2,"maxExperienceYears":6,
                 "educationRequirement":"Bachelor's degree",
                 "skills":[{"name":"Java","required":true},{"name":"Spring Boot","required":false}]}
                """.formatted(title, employmentType, location);
    }

    @Test
    void jobWithoutCompanyIsRejected() throws Exception {
        String token = registerAndGetToken("no-company-recruiter@example.com", "RECRUITER");
        mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobBody("Backend Engineer", "Remote", "FULL_TIME")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fullJobLifecycle() throws Exception {
        String recruiterToken = registerAndGetToken("job-recruiter@example.com", "RECRUITER");
        createCompany(recruiterToken, "Job Lifecycle Co");

        String createResponse = mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobBody("Backend Engineer", "Remote", "FULL_TIME")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status", equalTo("DRAFT")))
                .andExpect(jsonPath("$.data.skills", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        String jobId = objectMapper.readTree(createResponse).get("data").get("id").asText();

        String candidateToken = registerAndGetToken("job-candidate@example.com", "CANDIDATE");

        // Draft jobs are not visible to non-owners.
        mockMvc.perform(get("/api/jobs/" + jobId).header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/jobs").header("Authorization", "Bearer " + candidateToken)
                        .param("keyword", "Backend"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));

        mockMvc.perform(post("/api/jobs/" + jobId + "/publish")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", equalTo("PUBLISHED")));

        mockMvc.perform(get("/api/jobs/" + jobId).header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title", equalTo("Backend Engineer")));

        mockMvc.perform(get("/api/jobs").header("Authorization", "Bearer " + candidateToken)
                        .param("keyword", "Backend")
                        .param("skills", "Java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)));

        mockMvc.perform(get("/api/jobs").header("Authorization", "Bearer " + candidateToken)
                        .param("skills", "NonexistentSkill"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));

        // Only draft jobs can be deleted.
        mockMvc.perform(delete("/api/jobs/" + jobId).header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/jobs/" + jobId + "/close")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", equalTo("CLOSED")));

        mockMvc.perform(get("/api/jobs").header("Authorization", "Bearer " + candidateToken)
                        .param("keyword", "Backend"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));
    }

    @Test
    void recruiterFromAnotherCompanyCannotManageJob() throws Exception {
        String ownerToken = registerAndGetToken("job-owner@example.com", "RECRUITER");
        createCompany(ownerToken, "Owner Co");
        String createResponse = mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobBody("Data Engineer", "NYC", "CONTRACT")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String jobId = objectMapper.readTree(createResponse).get("data").get("id").asText();

        String otherToken = registerAndGetToken("job-intruder@example.com", "RECRUITER");
        createCompany(otherToken, "Intruder Co");

        mockMvc.perform(post("/api/jobs/" + jobId + "/publish")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void recruiterCanSeeOwnDraftJobsViaMineEndpoint() throws Exception {
        String token = registerAndGetToken("mine-recruiter@example.com", "RECRUITER");
        createCompany(token, "Mine Co");
        mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobBody("QA Engineer", "Austin", "PART_TIME")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/jobs/mine").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].status", equalTo("DRAFT")));
    }
}
