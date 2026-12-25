package io.github.saniya513.fraudalert.rules;

import static io.github.saniya513.fraudalert.rules.RuleFixtures.context;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.past;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.pastNoMoneyMoved;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.properties;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.transfer;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class DailyLimitRuleTest {

    private final DailyLimitRule rule = new DailyLimitRule(properties());

    @Test
    void reaching_exactly_the_limit_is_allowed() {
        var ctx = context(transfer("5000.00")).with(past("20000.00", Duration.ofHours(2))).build();
        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void one_cent_over_the_limit_is_rejected() {
        var ctx = context(transfer("5000.01")).with(past("20000.00", Duration.ofHours(2))).build();

        var hit = rule.evaluate(ctx).orElseThrow();
        assertThat(hit.action()).isEqualTo(Decision.REJECT);
        assertThat(hit.points()).isEqualTo(100);
        assertThat(hit.message()).isEqualTo("Today's total would be $25,000.01, over the $25,000.00 daily limit");
    }

    @Test
    void yesterday_in_toronto_does_not_count_even_within_24_hours() {
        // NOW is 2:05 pm in Toronto, so 15 hours ago was 11:05 pm yesterday.
        var ctx = context(transfer("10000.00")).with(past("20000.00", Duration.ofHours(15))).build();
        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void rejected_or_reversed_transfers_moved_no_money_so_they_do_not_count() {
        var ctx = context(transfer("10000.00")).with(pastNoMoneyMoved("20000.00", Duration.ofHours(1))).build();
        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void one_transfer_over_the_limit_on_its_own_is_rejected() {
        assertThat(rule.evaluate(context(transfer("25000.01")).build())).isPresent();
    }
}
