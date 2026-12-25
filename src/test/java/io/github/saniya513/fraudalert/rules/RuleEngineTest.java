package io.github.saniya513.fraudalert.rules;

import static io.github.saniya513.fraudalert.rules.RuleFixtures.context;
import static io.github.saniya513.fraudalert.rules.RuleFixtures.transfer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class RuleEngineTest {

    private final RuleContext ctx = context(transfer("100.00")).build();

    private static FraudRule firing(String code, Decision action, int points) {
        FraudRule rule = mock(FraudRule.class);
        when(rule.evaluate(any())).thenReturn(Optional.of(new RuleHit(code, action, points, code + " fired")));
        return rule;
    }

    private static FraudRule quiet() {
        FraudRule rule = mock(FraudRule.class);
        when(rule.evaluate(any())).thenReturn(Optional.empty());
        return rule;
    }

    @Test
    void no_rules_fired_means_allow_with_zero_score() {
        var verdict = new RuleEngine(List.of(quiet(), quiet())).evaluate(ctx);
        assertThat(verdict.decision()).isEqualTo(Decision.ALLOW);
        assertThat(verdict.riskScore()).isZero();
        assertThat(verdict.hits()).isEmpty();
    }

    @Test
    void strictest_action_wins_whatever_the_order() {
        var verdict = new RuleEngine(List.of(
                firing("A", Decision.HOLD, 10), firing("B", Decision.REJECT, 20), firing("C", Decision.HOLD, 5)))
                .evaluate(ctx);
        assertThat(verdict.decision()).isEqualTo(Decision.REJECT);
        assertThat(verdict.riskScore()).isEqualTo(35);
        assertThat(verdict.hits()).extracting(RuleHit::code).containsExactly("A", "B", "C");
    }

    @Test
    void score_is_capped_at_100() {
        var verdict = new RuleEngine(List.of(
                firing("A", Decision.HOLD, 40), firing("B", Decision.REJECT, 100))).evaluate(ctx);
        assertThat(verdict.riskScore()).isEqualTo(100);
    }

    @Test
    void every_rule_is_asked_even_after_a_reject() {
        FraudRule after = quiet();
        new RuleEngine(List.of(firing("A", Decision.REJECT, 100), after)).evaluate(ctx);
        verify(after).evaluate(ctx);
    }

    @Test
    void all_six_real_rules_together() {
        var props = RuleFixtures.properties();
        var engine = new RuleEngine(List.of(new LargeAmountRule(props), new RapidFireRule(props),
                new BigFirstPaymentRule(props), new DailyLimitRule(props), new JustUnderLimitRule(props),
                new NewAccountBigSendRule(props)));
        var young = transfer("4250.00", RuleFixtures.NOW.minus(java.time.Duration.ofDays(4)));

        var verdict = engine.evaluate(context(young).newReceiver().build());

        assertThat(verdict.decision()).isEqualTo(Decision.HOLD);
        assertThat(verdict.riskScore()).isEqualTo(55);
        assertThat(verdict.hits()).extracting(RuleHit::code).containsExactly("BIG_FIRST_PAYMENT", "NEW_ACCOUNT_BIG_SEND");
    }
}
