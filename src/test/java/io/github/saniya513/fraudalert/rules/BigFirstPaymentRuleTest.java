package io.github.saniya513.fraudalert.rules;

import static io.github.saniya513.fraudalert.rules.RuleFixtures.context;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.properties;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.transfer;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BigFirstPaymentRuleTest {

    private final BigFirstPaymentRule rule = new BigFirstPaymentRule(properties());

    @ParameterizedTest(name = "new receiver, ${0} fires: {1}")
    @CsvSource({"2999.99, false", "3000.00, true", "8000.00, true"})
    void fires_for_new_receiver_from_three_thousand(String amount, boolean fires) {
        assertThat(rule.evaluate(context(transfer(amount)).newReceiver().build()).isPresent()).isEqualTo(fires);
    }

    @Test
    void receiver_paid_before_is_trusted() {
        assertThat(rule.evaluate(context(transfer("8000.00")).build())).isEmpty();
    }

    @Test
    void explains_itself() {
        var hit = rule.evaluate(context(transfer("4250.00")).newReceiver().build()).orElseThrow();
        assertThat(hit.code()).isEqualTo("BIG_FIRST_PAYMENT");
        assertThat(hit.points()).isEqualTo(30);
        assertThat(hit.message()).isEqualTo("First transfer to this receiver and $3,000.00 or more");
    }
}
