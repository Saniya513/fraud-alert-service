package io.github.saniya513.fraudalert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import io.github.saniya513.fraudalert.IntegrationTest;
import io.github.saniya513.fraudalert.domain.AlertRepository;
import io.github.saniya513.fraudalert.domain.AlertStatus;
import io.github.saniya513.fraudalert.domain.FraudCheckRepository;
import io.github.saniya513.fraudalert.domain.Outcome;

import tools.jackson.databind.JsonNode;

class AlertsTest extends IntegrationTest {

    private static final Instant AT = Instant.parse("2027-04-01T15:00:00Z");

    @Autowired
    FraudCheckRepository checks;

    @Autowired
    AlertRepository alerts;

    private UUID id(JsonNode answer) {
        return UUID.fromString(answer.get("transferId").asString());
    }

    @Test
    void hold_opens_an_alert_and_allow_does_not() throws Exception {
        JsonNode held = check(transfer(newAccount(), newAccount(), "11000.00", AT));
        JsonNode allowed = check(transfer(newAccount(), newAccount(), "11.00", AT));

        var heldCheck = checks.findByTransferId(id(held)).orElseThrow();
        var allowedCheck = checks.findByTransferId(id(allowed)).orElseThrow();
        var alert = alerts.findByCheck(heldCheck).orElseThrow();
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.OPEN);
        assertThat(alert.getSeverity().label()).isEqualTo("Hold");
        assertThat(alerts.findByCheck(allowedCheck)).isEmpty();
    }

    @Test
    void open_alerts_are_listed_riskiest_first() throws Exception {
        // Score 100: rejected for the daily limit (plus large amount).
        JsonNode rejected = check(transfer(newAccount(), newAccount(), "30000.00", AT));
        // Score 40: large amount only.
        JsonNode held = check(transfer(newAccount(), newAccount(), "10500.00", AT));

        String body = mvc.perform(getAuthed("/api/v1/alerts?status=Open&size=100"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode items = json.readTree(body).get("items");

        int rejectedAt = -1;
        int heldAt = -1;
        int previous = Integer.MAX_VALUE;
        for (int i = 0; i < items.size(); i++) {
            JsonNode item = items.get(i);
            assertThat(item.get("riskScore").asInt()).isLessThanOrEqualTo(previous);
            previous = item.get("riskScore").asInt();
            if (item.get("transferId").asString().equals(id(rejected).toString())) rejectedAt = i;
            if (item.get("transferId").asString().equals(id(held).toString())) heldAt = i;
        }
        assertThat(rejectedAt).isNotNegative().isLessThan(heldAt);
        assertThat(items.get(rejectedAt).get("severity").asString()).isEqualTo("Reject");
        assertThat(items.get(rejectedAt).get("ruleCodes").toString()).contains("DAILY_LIMIT");
    }

    @Test
    void outcome_closes_the_alert_and_can_be_repeated_but_not_changed() throws Exception {
        JsonNode held = check(transfer(newAccount(), newAccount(), "12000.00", AT));

        mvc.perform(postOutcome(id(held), "Completed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("Completed"));
        mvc.perform(postOutcome(id(held), "Completed")).andExpect(status().isOk());
        mvc.perform(postOutcome(id(held), "Reversed"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Outcome already recorded"));

        var alert = alerts.findByCheck(checks.findByTransferId(id(held)).orElseThrow()).orElseThrow();
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.CLOSED);
        assertThat(alert.getOutcome()).isEqualTo(Outcome.COMPLETED);
        assertThat(alert.getClosedAt()).isEqualTo(Instant.parse("2027-02-03T20:00:00Z"));
    }

    @Test
    void unknown_alert_status_is_400() throws Exception {
        mvc.perform(getAuthed("/api/v1/alerts?status=Maybe")).andExpect(status().isBadRequest());
        mvc.perform(getAuthed("/api/v1/alerts?size=1000")).andExpect(status().isBadRequest());
    }
}
