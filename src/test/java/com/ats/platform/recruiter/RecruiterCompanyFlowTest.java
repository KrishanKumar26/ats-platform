package com.ats.platform.recruiter;

import static org.hamcrest.Matchers.equalTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class RecruiterCompanyFlowTest {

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

    @Test
    void createAndUpdateCompany() throws Exception {
        String token = registerAndGetToken("recruiter-company@example.com", "RECRUITER");

        mockMvc.perform(get("/api/recruiters/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.company", equalTo(null)));

        String createBody = """
                {"name":"Acme Corp","website":"https://acme.example","industry":"Software","location":"Remote"}
                """;
        String createResponse = mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name", equalTo("Acme Corp")))
                .andReturn().getResponse().getContentAsString();
        String companyId = objectMapper.readTree(createResponse).get("data").get("id").asText();

        // A recruiter who already belongs to a company cannot create another one.
        mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isBadRequest());

        String updateBody = """
                {"name":"Acme Corporation","website":"https://acme.example","industry":"Software","location":"Remote"}
                """;
        mockMvc.perform(put("/api/companies/" + companyId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name", equalTo("Acme Corporation")));

        mockMvc.perform(get("/api/companies/" + companyId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name", equalTo("Acme Corporation")));
    }

    @Test
    void candidateCannotCreateCompany() throws Exception {
        String token = registerAndGetToken("candidate-blocked@example.com", "CANDIDATE");
        String createBody = """
                {"name":"Should Fail Inc"}
                """;
        mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isForbidden());
    }

    @Test
    void recruiterCannotUpdateAnotherCompanysProfile() throws Exception {
        String tokenA = registerAndGetToken("recruiter-a@example.com", "RECRUITER");
        String tokenB = registerAndGetToken("recruiter-b@example.com", "RECRUITER");

        String createBody = """
                {"name":"Company A"}
                """;
        String createResponse = mockMvc.perform(post("/api/companies")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String companyId = objectMapper.readTree(createResponse).get("data").get("id").asText();

        mockMvc.perform(put("/api/companies/" + companyId)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Hijacked"}
                                """))
                .andExpect(status().isForbidden());
    }
}
