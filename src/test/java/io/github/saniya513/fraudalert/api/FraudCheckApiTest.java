package io.github.saniya513.fraudalert.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;

import io.github.saniya513.fraudalert.IntegrationTest;
import io.github.saniya513.fraudalert.domain.FraudCheckRepository;

import tools.jackson.databind.JsonNode;

class FraudCheckApiTest extends IntegrationTest {

    private static final Instant AT = Instant.parse("2027-02-03T19:05:00Z");

    @Autowired
    FraudCheckRepository checks;

    private static String resource(String path) throws Exception {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }

    // ---- The agreed contract -------------------------------------------------------------

    @Test
    void contract_example_request_gets_the_contract_example_answer() throws Exception {
        String request = resource("contract/fraud-check-request.json");
        JsonNode expected = json.readTree(resource("contract/fraud-check-response.json"));

        String body = mvc.perform(postCheck(request))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        JsonNode actual = json.readTree(body);

        // Same fields, same values, apart from the time it was checked.
        List<String> expectedFields = new ArrayList<>(expected.propertyNames());
        List<String> actualFields = new ArrayList<>(actual.propertyNames());
        assertThat(actualFields).containsExactlyElementsOf(expectedFields);
        for (String field : List.of("transferId", "decision", "riskScore", "reasons", "ruleSetVersion")) {
            assertThat(actual.get(field)).as(field).isEqualTo(expected.get(field));
        }
        assertThat(Instant.parse(actual.get("checkedAt").asString())).isNotNull();
    }

    @Test
    void accepts_csharp_style_timestamps_and_amount_without_decimals() throws Exception {
        var body = transfer(newAccount(), newAccount(), "25", AT);
        body.put("requestedAt", "2027-02-03T14:05:09.1234567-05:00");
        body.put("fromAccountOpenedAt", "2025-01-01T00:00:00Z");
        assertThat(check(body).get("decision").asString()).isEqualTo("Allow");
    }

    @Test
    void small_everyday_transfer_is_allowed_with_no_reasons() throws Exception {
        JsonNode answer = check(transfer(newAccount(), newAccount(), "42.50", AT));
        assertThat(answer.get("decision").asString()).isEqualTo("Allow");
        assertThat(answer.get("riskScore").asInt()).isZero();
        assertThat(answer.get("reasons").isEmpty()).isTrue();
        assertThat(answer.has("outcome")).isFalse();
    }

    // ---- Security ------------------------------------------------------------------------

    @Test
    void missing_api_key_is_401_problem_details() throws Exception {
        mvc.perform(post("/api/v1/fraud-checks").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(transfer(newAccount(), newAccount(), "10", AT))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Unauthorized"));
    }

    @Test
    void wrong_api_key_is_401_and_nothing_is_saved() throws Exception {
        var body = transfer(newAccount(), newAccount(), "10", AT);
        mvc.perform(post("/api/v1/fraud-checks").header("X-Api-Key", "not-the-key-at-all")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isUnauthorized());
        assertThat(checks.findByTransferId(UUID.fromString((String) body.get("transferId")))).isEmpty();
    }

    @Test
    void every_api_endpoint_needs_the_key() throws Exception {
        mvc.perform(get("/api/v1/rules")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/alerts")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/fraud-checks/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
    }

    @Test
    void health_and_api_docs_are_public() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/fraud-checks']").exists());
    }

    // ---- Validation ----------------------------------------------------------------------

    @Test
    void negative_amount_is_400_naming_the_field() throws Exception {
        mvc.perform(postCheck(transfer(newAccount(), newAccount(), "-5.00", AT)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    void three_decimal_places_is_400() throws Exception {
        mvc.perform(postCheck(transfer(newAccount(), newAccount(), "10.005", AT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    void bad_currency_and_missing_fields_are_400() throws Exception {
        var body = transfer(newAccount(), newAccount(), "10.00", AT);
        body.put("currency", "cad");
        body.remove("toAccountId");
        mvc.perform(postCheck(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currency").exists())
                .andExpect(jsonPath("$.errors.toAccountId").exists());
    }

    @Test
    void broken_json_or_bad_uuid_is_400() throws Exception {
        mvc.perform(postCheck("{ not json")).andExpect(status().isBadRequest());
        var body = transfer(newAccount(), newAccount(), "10.00", AT);
        body.put("transferId", "not-a-uuid");
        mvc.perform(postCheck(body)).andExpect(status().isBadRequest());
    }

    // ---- Safe retries --------------------------------------------------------------------

    @Test
    void same_transfer_twice_gets_the_same_saved_answer() throws Exception {
        var body = transfer(newAccount(), newAccount(), "12000.00", AT);
        JsonNode first = check(body);
        JsonNode second = check(body);

        assertThat(second).isEqualTo(first);
        assertThat(first.get("decision").asString()).isEqualTo("Hold");
        assertThat(checks.count()).isPositive();
    }

    @Test
    void same_transfer_id_with_different_details_is_409() throws Exception {
        var body = transfer(newAccount(), newAccount(), "100.00", AT);
        check(body);
        body.put("amount", new BigDecimal("900.00"));
        mvc.perform(postCheck(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Transfer details changed"));
    }

    @Test
    void saved_verdict_can_be_read_back() throws Exception {
        var body = transfer(newAccount(), newAccount(), "15000.00", AT);
        check(body);
        mvc.perform(getAuthed("/api/v1/fraud-checks/" + body.get("transferId")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("Hold"))
                .andExpect(jsonPath("$.reasons[0].code").value("LARGE_AMOUNT"));
    }

    @Test
    void unknown_transfer_is_404() throws Exception {
        mvc.perform(getAuthed("/api/v1/fraud-checks/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Transfer not found"));
    }

    // ---- Extras --------------------------------------------------------------------------

    @Test
    void correlation_id_is_echoed_back() throws Exception {
        String id = UUID.randomUUID().toString();
        mvc.perform(postCheck(transfer(newAccount(), newAccount(), "10.00", AT)).header("X-Correlation-Id", id))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", id));
    }

    @Test
    void rules_endpoint_lists_all_six_with_their_limits() throws Exception {
        mvc.perform(getAuthed("/api/v1/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("2027.1"))
                .andExpect(jsonPath("$.rules.length()").value(6))
                .andExpect(jsonPath("$.rules[0].code").value("LARGE_AMOUNT"))
                .andExpect(jsonPath("$.rules[0].description").value("$10,000.00 or more in one transfer"))
                .andExpect(jsonPath("$.rules[3].action").value("Reject"));
    }
}
