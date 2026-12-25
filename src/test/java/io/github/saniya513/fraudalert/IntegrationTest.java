package io.github.saniya513.fraudalert;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.postgresql.PostgreSQLContainer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Starts the whole app against a real PostgreSQL in Docker (Testcontainers). The container is
 * shared by every integration test class, and each test uses fresh random account IDs, so tests
 * never see each other's data.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {

    public static final String API_KEY = "test-key-0123456789abcdef";

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JsonMapper json;

    protected static String newAccount() {
        return UUID.randomUUID().toString();
    }

    /** A transfer as a JSON-ready map, with sensible defaults that trigger no rules. */
    protected static Map<String, Object> transfer(String from, String to, String amount, Instant requestedAt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("transferId", UUID.randomUUID().toString());
        body.put("fromAccountId", from);
        body.put("toAccountId", to);
        body.put("senderUserId", "user-" + from.substring(0, 8));
        body.put("amount", new BigDecimal(amount));
        body.put("currency", "CAD");
        body.put("requestedAt", requestedAt.toString());
        body.put("fromAccountOpenedAt", requestedAt.minus(Duration.ofDays(400)).toString());
        return body;
    }

    protected MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder request) {
        return request.header("X-Api-Key", API_KEY);
    }

    protected MockHttpServletRequestBuilder postCheck(Object body) throws Exception {
        return authed(post("/api/v1/fraud-checks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body instanceof String s ? s : json.writeValueAsString(body)));
    }

    protected MockHttpServletRequestBuilder postOutcome(Object transferId, String status) {
        return authed(post("/api/v1/fraud-checks/" + transferId + "/outcome")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\",\"decidedAt\":\"2027-02-03T20:00:00+00:00\"}"));
    }

    protected MockHttpServletRequestBuilder getAuthed(String url) {
        return authed(get(url));
    }

    /** Posts a check and returns the parsed answer, failing on anything but 200. */
    protected JsonNode check(Map<String, Object> body) throws Exception {
        String response = mvc.perform(postCheck(body))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response);
    }
}
