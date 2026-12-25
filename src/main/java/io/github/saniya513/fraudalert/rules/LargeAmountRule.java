package io.github.saniya513.fraudalert.rules;

import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Holds any single transfer at or above the large amount threshold. */
@Component
@Order(1)
public class LargeAmountRule implements FraudRule {

    private final FraudRulesProperties.LargeAmount settings;

    public LargeAmountRule(FraudRulesProperties properties) {
        this.settings = properties.largeAmount();
    }

    @Override public String code() { return "LARGE_AMOUNT"; }
    @Override public Decision action() { return Decision.HOLD; }
    @Override public int points() { return 40; }

    @Override
    public String description() {
        return Money.format(settings.threshold()) + " or more in one transfer";
    }

    @Override
    public Optional<RuleHit> evaluate(RuleContext context) {
        if (context.transfer().amount().compareTo(settings.threshold()) >= 0) {
            return hit("Transfer of " + Money.format(context.transfer().amount()) + " is "
                    + Money.format(settings.threshold()) + " or more");
        }
        return Optional.empty();
    }
}
