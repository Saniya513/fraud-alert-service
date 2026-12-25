package io.github.saniya513.fraudalert.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.github.saniya513.fraudalert.rules.Transfer;

class RequestHashTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Instant AT = Instant.parse("2027-02-03T14:05:09Z");

    private static Transfer t(String amount, String to) {
        return new Transfer(ID, "from", to, "user", new BigDecimal(amount), "CAD", AT, AT.minusSeconds(86400));
    }

    @Test
    void same_details_give_the_same_hash_even_if_written_differently() {
        assertThat(RequestHash.of(t("4250.00", "to"))).isEqualTo(RequestHash.of(t("4250", "to")));
    }

    @Test
    void different_amount_or_receiver_changes_the_hash() {
        assertThat(RequestHash.of(t("4250.00", "to"))).isNotEqualTo(RequestHash.of(t("4250.01", "to")));
        assertThat(RequestHash.of(t("4250.00", "to"))).isNotEqualTo(RequestHash.of(t("4250.00", "other")));
    }
}
