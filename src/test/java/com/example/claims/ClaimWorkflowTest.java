package com.example.claims;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClaimWorkflowTest {
    @Autowired MockMvc api;
    @Autowired ObjectMapper json;

    @Test
    void claimMovesFromSubmissionThroughInformationRequestToApproval() throws Exception {
        String path = submit();
        api.perform(as(get(path), "claimant2")).andExpect(status().isNotFound());
        api.perform(as(post(path + "/pickup"), "claimant")).andExpect(status().isForbidden());
        transition(path + "/pickup", "officer", null, "IN_REVIEW");
        api.perform(as(post(path + "/pickup"), "officer2")).andExpect(status().isConflict());
        transition(path + "/request-info", "officer", """
                {"message":"Provide the repair estimate"}
                """, "NEEDS_INFO");
        api.perform(as(post(path + "/decision"), "officer").contentType("application/json")
                .content("""
                        {"outcome":"APPROVED","reason":"Reviewed"}
                        """)).andExpect(status().isConflict());
        transition(path + "/respond", "claimant", """
                {"message":"The repair estimate is 12000 INR"}
                """, "IN_REVIEW");
        transition(path + "/decision", "officer", """
                {"outcome":"APPROVED","reason":"Repair estimate accepted"}
                """, "APPROVED");
        api.perform(as(get(path), "claimant")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.decisionReason").value("Repair estimate accepted"));
    }

    @Test
    void assignedOfficerCanRejectAnInReviewClaim() throws Exception {
        String path = submit();
        transition(path + "/pickup", "officer", null, "IN_REVIEW");
        transition(path + "/decision", "officer", """
                {"outcome":"REJECTED","reason":"Incident outside coverage"}
                """, "REJECTED");
    }

    private String submit() throws Exception {
        String body = api.perform(as(post("/api/claims"), "claimant").contentType("application/json")
                .content("""
                        {"type":"MOTOR","incidentDate":"2025-01-10","description":"Rear bumper damage"}
                        """)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andReturn().getResponse().getContentAsString();
        return "/api/claims/" + json.readTree(body).get("id").asText();
    }

    private void transition(String path, String user, String body, String expected) throws Exception {
        var request = as(post(path), user);
        if (body != null) {
            request.contentType("application/json").content(body);
        }
        api.perform(request).andExpect(status().isOk()).andExpect(jsonPath("$.status").value(expected));
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String user) {
        String credentials = Base64.getEncoder().encodeToString(
                (user + ":demo123").getBytes(StandardCharsets.UTF_8));
        return request.header("Authorization", "Basic " + credentials);
    }
}
