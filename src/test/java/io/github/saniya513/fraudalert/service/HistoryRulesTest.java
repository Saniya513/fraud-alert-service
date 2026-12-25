package io.github.saniya513.fraudalert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.saniya513.fraudalert.IntegrationTest;

import tools.jackson.databind.JsonNode;

/** The rules that need memory, run end to end against the real database. */
class HistoryRulesTest extends IntegrationTest {

    /** 2:05 pm in Toronto. */
    private static final Instant AT = Instant.parse("2027-03-10T18:05:00Z");

    private static List<String> codes(JsonNode answer) {
        List<String> codes = new ArrayList<>();
        answer.get("reasons").forEach(r -> codes.add(r.get("code").asString()));
        return codes;
    }

    @Test
    void sixth_quick_transfer_is_held_for_rapid_fire() throws Exception {
        String from = newAccount();
        String to = newAccount();
        for (int i = 0; i < 5; i++) {
            JsonNode answer = check(transfer(from, to, "20.00", AT.plusSeconds(60L * i)));
            assertThat(answer.get("decision").asString()).as("transfer %d", i + 1).isEqualTo("Allow");
        }

        JsonNode sixth = check(transfer(from, to, "20.00", AT.plusSeconds(300)));

        assertThat(sixth.get("decision").asString()).isEqualTo("Hold");
        assertThat(codes(sixth)).containsExactly("RAPID_FIRE");
    }

    @Test
    void big_first_payment_is_held_but_the_next_one_to_the_same_receiver_is_not() throws Exception {
        String from = newAccount();
        String to = newAccount();
        check(transfer(from, to, "50.00", AT));

        JsonNode toNewPerson = check(transfer(from, newAccount(), "3500.00", AT.plusSeconds(60)));
        JsonNode toKnownPerson = check(transfer(from, to, "3500.00", AT.plusSeconds(120)));

        assertThat(codes(toNewPerson)).containsExactly("BIG_FIRST_PAYMENT");
        assertThat(toKnownPerson.get("decision").asString()).isEqualTo("Allow");
    }

    @Test
    void daily_limit_rejects_and_a_reversed_transfer_frees_the_room() throws Exception {
        String from = newAccount();
        String to = newAccount();
        check(transfer(from, to, "50.00", AT.minus(Duration.ofHours(3))));
        var big = transfer(from, to, "20000.00", AT.minus(Duration.ofHours(2)));
        assertThat(check(big).get("decision").asString()).isEqualTo("Hold"); // large amount

        JsonNode overLimit = check(transfer(from, to, "6000.00", AT));
        assertThat(overLimit.get("decision").asString()).isEqualTo("Reject");
        assertThat(codes(overLimit)).contains("DAILY_LIMIT");
        assertThat(overLimit.get("riskScore").asInt()).isEqualTo(100);

        // An admin rejects the held $20,000, so that money never left.
        mvc.perform(postOutcome(big.get("transferId"), "Reversed")).andExpect(status().isOk());

        JsonNode retry = check(transfer(from, to, "6000.00", AT.plusSeconds(60)));
        assertThat(retry.get("decision").asString()).isEqualTo("Allow");
    }

    @Test
    void third_transfer_just_under_ten_thousand_is_held() throws Exception {
        String from = newAccount();
        String to = newAccount();
        // Yesterday evening in Toronto: inside the 24 hour window, but not today's daily total.
        check(transfer(from, to, "100.00", AT.minus(Duration.ofHours(22))));
        check(transfer(from, to, "9800.00", AT.minus(Duration.ofHours(20))));
        check(transfer(from, to, "9500.00", AT.minus(Duration.ofHours(16))));

        JsonNode third = check(transfer(from, to, "9900.00", AT));

        assertThat(third.get("decision").asString()).isEqualTo("Hold");
        assertThat(codes(third)).contains("JUST_UNDER_LIMIT");
    }

    @Test
    void new_account_big_send_is_held() throws Exception {
        String from = newAccount();
        String to = newAccount();
        check(transfer(from, to, "10.00", AT.minus(Duration.ofHours(1))));
        var body = transfer(from, to, "2500.00", AT);
        body.put("fromAccountOpenedAt", AT.minus(Duration.ofDays(2)).toString());

        JsonNode answer = check(body);

        assertThat(codes(answer)).containsExactly("NEW_ACCOUNT_BIG_SEND");
        assertThat(answer.get("reasons").get(0).get("message").asString()).isEqualTo("Sending account is 2 days old");
    }

    @Test
    void other_accounts_history_never_counts() throws Exception {
        String busy = newAccount();
        String to = newAccount();
        for (int i = 0; i < 6; i++) {
            check(transfer(busy, to, "20.00", AT.plusSeconds(i)));
        }
        JsonNode quiet = check(transfer(newAccount(), to, "20.00", AT.plusSeconds(10)));
        assertThat(quiet.get("decision").asString()).isEqualTo("Allow");
    }

    @Test
    void transfers_with_the_same_timestamp_still_count() throws Exception {
        String from = newAccount();
        String to = newAccount();
        check(transfer(from, to, "20000.00", AT));

        JsonNode sameSecond = check(transfer(from, to, "6000.00", AT));

        assertThat(sameSecond.get("decision").asString()).isEqualTo("Reject");
        assertThat(codes(sameSecond)).containsExactly("DAILY_LIMIT");
    }

    @Test
    void outcome_for_an_unknown_transfer_is_404() throws Exception {
        mvc.perform(postOutcome(java.util.UUID.randomUUID(), "Completed"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Transfer not found"));
    }
}
