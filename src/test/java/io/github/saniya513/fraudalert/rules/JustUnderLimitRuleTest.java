package io.github.saniya513.fraudalert.rules;

import static io.github.saniya513.fraudalert.rules.RuleFixtures.context;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.past;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.pastNoMoneyMoved;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.properties;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.transfer;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JustUnderLimitRuleTest {

    private final JustUnderLimitRule rule = new JustUnderLimitRule(properties());

    @Test
    void third_transfer_just_under_ten_thousand_in_a_day_is_held() {
        var ctx = context(transfer("9500.00"))
                .with(past("9900.00", Duration.ofHours(20)), past("9000.00", Duration.ofHours(3))).build();

        var hit = rule.evaluate(ctx).orElseThrow();
        assertThat(hit.code()).isEqualTo("JUST_UNDER_LIMIT");
        assertThat(hit.action()).isEqualTo(Decision.HOLD);
        assertThat(hit.message()).isEqualTo("3 transfers between $9,000.00 and $9,999.99 in 24 hours");
    }

    @Test
    void second_one_is_not_enough() {
        var ctx = context(transfer("9500.00")).with(past("9900.00", Duration.ofHours(3))).build();
        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @ParameterizedTest(name = "${0} is outside the band")
    @ValueSource(strings = {"8999.99", "10000.00", "50.00"})
    void current_transfer_outside_the_band_never_fires(String amount) {
        var ctx = context(transfer(amount))
                .with(past("9900.00", Duration.ofHours(5)), past("9100.00", Duration.ofHours(3))).build();
        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void older_than_24_hours_or_rejected_does_not_count() {
        var ctx = context(transfer("9500.00"))
                .with(past("9900.00", Duration.ofHours(25)), pastNoMoneyMoved("9100.00", Duration.ofHours(3))).build();
        assertThat(rule.evaluate(ctx)).isEmpty();
    }
}
