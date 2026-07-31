package com.ats.platform.resume;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class ResumeFlowTest {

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

    private MockMultipartFile resumeFile(String name) {
        return new MockMultipartFile("file", name, "application/pdf", "dummy pdf content".getBytes());
    }

    @Test
    void uploadListDownloadAndVersionResumes() throws Exception {
        String token = registerCandidateAndGetToken("resume-candidate@example.com");

        String uploadResponse = mockMvc.perform(multipart("/api/resumes")
                        .file(resumeFile("resume-v1.pdf"))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.version", equalTo(1)))
                .andExpect(jsonPath("$.data.primary", equalTo(true)))
                .andReturn().getResponse().getContentAsString();
        String firstResumeId = objectMapper.readTree(uploadResponse).get("data").get("id").asText();

        String secondUploadResponse = mockMvc.perform(multipart("/api/resumes")
                        .file(resumeFile("resume-v2.pdf"))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.version", equalTo(2)))
                .andExpect(jsonPath("$.data.primary", equalTo(true)))
                .andReturn().getResponse().getContentAsString();
        String secondResumeId = objectMapper.readTree(secondUploadResponse).get("data").get("id").asText();

        mockMvc.perform(get("/api/resumes").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));

        mockMvc.perform(get("/api/resumes/" + firstResumeId + "/download")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Setting the first (older) version back to primary should flip the flag.
        mockMvc.perform(patch("/api/resumes/" + firstResumeId + "/primary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.primary", equalTo(true)));

        mockMvc.perform(delete("/api/resumes/" + secondResumeId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/resumes").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));
    }

    @Test
    void rejectsUnsupportedFileType() throws Exception {
        String token = registerCandidateAndGetToken("resume-bad-type@example.com");
        MockMultipartFile file = new MockMultipartFile("file", "resume.exe", "application/octet-stream", "bad".getBytes());

        mockMvc.perform(multipart("/api/resumes")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void candidateCannotAccessAnotherCandidatesResume() throws Exception {
        String ownerToken = registerCandidateAndGetToken("resume-owner@example.com");
        String otherToken = registerCandidateAndGetToken("resume-other@example.com");

        String uploadResponse = mockMvc.perform(multipart("/api/resumes")
                        .file(resumeFile("owner-resume.pdf"))
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String resumeId = objectMapper.readTree(uploadResponse).get("data").get("id").asText();

        mockMvc.perform(get("/api/resumes/" + resumeId + "/download")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
    }
}
