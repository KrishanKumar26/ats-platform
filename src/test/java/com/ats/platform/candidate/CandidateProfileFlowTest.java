package com.ats.platform.candidate;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class CandidateProfileFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String registerCandidateAndGetToken(String email) throws Exception {
        String body = """
                {"email":"%s","password":"SuperSecret123","fullName":"Test Candidate","role":"CANDIDATE"}
                """.formatted(email);
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("data").get("accessToken").asText();
    }

    @Test
    void updateProfileAndManageSkills() throws Exception {
        String token = registerCandidateAndGetToken("profile-candidate@example.com");

        mockMvc.perform(get("/api/candidates/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skills", hasSize(0)));

        String updateBody = """
                {"phone":"1234567890","location":"Remote","headline":"Backend Engineer",
                 "summary":"5 years experience","currentTitle":"Senior Developer","totalExperienceYears":5.5}
                """;
        mockMvc.perform(put("/api/candidates/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.headline", equalTo("Backend Engineer")));

        String addSkillBody = """
                {"name":"Java","proficiency":"ADVANCED"}
                """;
        String skillResponse = mockMvc.perform(post("/api/candidates/me/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addSkillBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name", equalTo("Java")))
                .andReturn().getResponse().getContentAsString();

        // Adding the same skill again must be rejected.
        mockMvc.perform(post("/api/candidates/me/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addSkillBody))
                .andExpect(status().isConflict());

        String skillId = objectMapper.readTree(skillResponse).get("data").get("skillId").asText();

        mockMvc.perform(get("/api/candidates/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skills", hasSize(1)));

        mockMvc.perform(delete("/api/candidates/me/skills/" + skillId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/candidates/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skills", hasSize(0)));
    }

    @Test
    void recruiterCannotAccessCandidateEndpoints() throws Exception {
        String body = """
                {"email":"recruiter-blocked@example.com","password":"SuperSecret123","fullName":"Rec","role":"RECRUITER"}
                """;
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(response).get("data").get("accessToken").asText();

        mockMvc.perform(get("/api/candidates/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
