package io.github.saniya513.fraudalert.rules;

import java.util.Optional;

/**
 * One fraud rule. Every Spring bean that implements this is picked up by {@link RuleEngine}, so a
 * new rule is one new class (plus its test) and nothing else changes.
 */
public interface FraudRule {

    /** Short stable code sent to the caller, such as LARGE_AMOUNT. */
    String code();

    /** Plain-English summary, shown by GET /api/v1/rules. */
    String description();

    Decision action();

    int points();

    Optional<RuleHit> evaluate(RuleContext context);

    default Optional<RuleHit> hit(String message) {
        return Optional.of(new RuleHit(code(), action(), points(), message));
    }
}
