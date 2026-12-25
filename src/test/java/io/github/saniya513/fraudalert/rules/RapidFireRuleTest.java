package io.github.saniya513.fraudalert.rules;

import static io.github.saniya513.fraudalert.rules.RuleFixtures.context;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.past;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.pastNoMoneyMoved;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.properties;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.transfer;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class RapidFireRuleTest {

    private final RapidFireRule rule = new RapidFireRule(properties());

    private static PastTransfer minutesAgo(long minutes) {
        return past("20.00", Duration.ofMinutes(minutes));
    }

    @Test
    void sixth_transfer_in_ten_minutes_is_held() {
        var ctx = context(transfer("20.00"))
                .with(minutesAgo(1), minutesAgo(2), minutesAgo(3), minutesAgo(4), minutesAgo(5)).build();

        var hit = rule.evaluate(ctx).orElseThrow();
        assertThat(hit.action()).isEqualTo(Decision.HOLD);
        assertThat(hit.message()).isEqualTo("Transfer number 6 from this account in 10 minutes");
    }

    @Test
    void fifth_transfer_is_fine() {
        var ctx = context(transfer("20.00"))
                .with(minutesAgo(1), minutesAgo(2), minutesAgo(3), minutesAgo(4)).build();
        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void transfers_older_than_ten_minutes_do_not_count() {
        var ctx = context(transfer("20.00"))
                .with(minutesAgo(1), minutesAgo(2), minutesAgo(3), minutesAgo(4), minutesAgo(11)).build();
        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void rejected_attempts_still_count_because_retrying_is_the_signal() {
        var ctx = context(transfer("20.00")).with(
                pastNoMoneyMoved("20.00", Duration.ofMinutes(1)), pastNoMoneyMoved("20.00", Duration.ofMinutes(2)),
                minutesAgo(3), minutesAgo(4), minutesAgo(5)).build();
        assertThat(rule.evaluate(ctx)).isPresent();
    }
}
