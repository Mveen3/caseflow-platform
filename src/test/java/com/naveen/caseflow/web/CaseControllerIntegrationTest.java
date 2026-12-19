package com.naveen.caseflow.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.naveen.caseflow.config.CorrelationIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CaseControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullWorkflowLifecycleProducesOrderedAuditTrailAndRejectsInvalidJump() throws Exception {
        String createBody = """
                {
                  "title": "Database connection pool exhausted",
                  "description": "Spike observed on prod-api pods",
                  "caseType": "INCIDENT",
                  "priority": "CRITICAL",
                  "assignee": "platform-oncall",
                  "createdBy": "alice"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/cases")
                        .header(CorrelationIdFilter.HEADER_NAME, "corr-test-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(header().string(CorrelationIdFilter.HEADER_NAME, "corr-test-123"))
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.version").value(0))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String caseId = created.get("id").asText();

        mockMvc.perform(get("/api/v1/cases/{id}", caseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Database connection pool exhausted"));

        mockMvc.perform(get("/api/v1/cases").param("status", "OPEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem(caseId)));

        transition(caseId, "TRIAGED", "bob", "Confirmed impact", 1);
        transition(caseId, "IN_PROGRESS", "carol", "Increased Hikari pool limit", 2);
        transition(caseId, "RESOLVED", "carol", "Latency back to baseline", 3);
        transition(caseId, "CLOSED", "alice", "Verified post-deployment", 4);

        mockMvc.perform(post("/api/v1/cases/{id}/transition", caseId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetStatus": "OPEN",
                                  "actor": "alice",
                                  "note": "Should be rejected"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Invalid Workflow Transition"));

        mockMvc.perform(get("/api/v1/cases/{id}/events", caseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].toStatus").value("OPEN"))
                .andExpect(jsonPath("$[1].toStatus").value("TRIAGED"))
                .andExpect(jsonPath("$[2].toStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[3].toStatus").value("RESOLVED"))
                .andExpect(jsonPath("$[4].toStatus").value("CLOSED"));
    }

    @Test
    void rejectsMalformedPayloadAndMissingCase() throws Exception {
        mockMvc.perform(post("/api/v1/cases")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "   ",
                                  "caseType": "INCIDENT",
                                  "priority": "LOW",
                                  "createdBy": "alice"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists());

        mockMvc.perform(get("/api/v1/cases/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Case Not Found"));
    }

    @Test
    void exposesHealthProbes() throws Exception {
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private void transition(String caseId, String targetStatus, String actor, String note, int expectedVersion)
            throws Exception {
        String payload = """
                {
                  "targetStatus": "%s",
                  "actor": "%s",
                  "note": "%s"
                }
                """.formatted(targetStatus, actor, note);

        mockMvc.perform(post("/api/v1/cases/{id}/transition", caseId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(targetStatus))
                .andExpect(jsonPath("$.version").value(expectedVersion));
    }
}
