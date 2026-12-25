package io.github.saniya513.fraudalert.rules;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

/** Runs every rule. The strictest action wins and the points add up, capped at 100. */
@Component
public class RuleEngine {

    public static final int MAX_SCORE = 100;

    private final List<FraudRule> rules;

    public RuleEngine(List<FraudRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public List<FraudRule> rules() {
        return rules;
    }

    public Verdict evaluate(RuleContext context) {
        Decision decision = Decision.ALLOW;
        int score = 0;
        List<RuleHit> hits = new ArrayList<>();
        for (FraudRule rule : rules) {
            var hit = rule.evaluate(context);
            if (hit.isPresent()) {
                hits.add(hit.get());
                decision = decision.strictest(hit.get().action());
                score += hit.get().points();
            }
        }
        return new Verdict(decision, Math.min(score, MAX_SCORE), hits);
    }
}
