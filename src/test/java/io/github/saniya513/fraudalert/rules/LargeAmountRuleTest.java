package io.github.saniya513.fraudalert.rules;

import static io.github.saniya513.fraudalert.rules.RuleFixtures.context;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.properties;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.transfer;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LargeAmountRuleTest {

    private final LargeAmountRule rule = new LargeAmountRule(properties());

    @ParameterizedTest(name = "${0} fires: {1}")
    @CsvSource({
            "0.01, false",
            "9999.99, false",
            "10000.00, true",
            "10000.01, true",
            "250000.00, true"
    })
    void fires_at_ten_thousand_or_more(String amount, boolean fires) {
        assertThat(rule.evaluate(context(transfer(amount)).build()).isPresent()).isEqualTo(fires);
    }

    @Test
    void explains_itself_and_asks_for_a_hold() {
        var hit = rule.evaluate(context(transfer("12500.50")).build()).orElseThrow();
        assertThat(hit.code()).isEqualTo("LARGE_AMOUNT");
        assertThat(hit.action()).isEqualTo(Decision.HOLD);
        assertThat(hit.points()).isEqualTo(40);
        assertThat(hit.message()).isEqualTo("Transfer of $12,500.50 is $10,000.00 or more");
    }
}
