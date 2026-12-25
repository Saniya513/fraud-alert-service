package io.github.saniya513.fraudalert.rules;

import static io.github.saniya513.fraudalert.rules.RuleFixtures.NOW;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.context;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.properties;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.transfer;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NewAccountBigSendRuleTest {

    private final NewAccountBigSendRule rule = new NewAccountBigSendRule(properties());

    @ParameterizedTest(name = "account {0} hours old, ${1}: fires {2}")
    @CsvSource({
            "96, 2000.00, true",
            "96, 1999.99, false",
            "167, 5000.00, true",
            "168, 5000.00, false",
            "2000, 5000.00, false"
    })
    void fires_for_young_accounts_sending_two_thousand_or_more(long hoursOld, String amount, boolean fires) {
        var t = transfer(amount, NOW.minus(Duration.ofHours(hoursOld)));
        assertThat(rule.evaluate(context(t).build()).isPresent()).isEqualTo(fires);
    }

    @Test
    void says_how_old_the_account_is() {
        assertThat(rule.evaluate(context(transfer("2500.00", NOW.minus(Duration.ofDays(4)))).build())
                .orElseThrow().message()).isEqualTo("Sending account is 4 days old");
        assertThat(rule.evaluate(context(transfer("2500.00", NOW.minus(Duration.ofHours(30)))).build())
                .orElseThrow().message()).isEqualTo("Sending account is 1 day old");
    }
}
