package io.github.saniya513.fraudalert.rules;

import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Holds a large first payment to a receiver this account has never paid before. */
@Component
@Order(3)
public class BigFirstPaymentRule implements FraudRule {

    private final FraudRulesProperties.BigFirstPayment settings;

    public BigFirstPaymentRule(FraudRulesProperties properties) {
        this.settings = properties.bigFirstPayment();
    }

    @Override public String code() { return "BIG_FIRST_PAYMENT"; }
    @Override public Decision action() { return Decision.HOLD; }
    @Override public int points() { return 30; }

    @Override
    public String description() {
        return "First ever transfer to this receiver and " + Money.format(settings.threshold()) + " or more";
    }

    @Override
    public Optional<RuleHit> evaluate(RuleContext context) {
        if (!context.hasPaidReceiverBefore() && context.transfer().amount().compareTo(settings.threshold()) >= 0) {
            return hit("First transfer to this receiver and " + Money.format(settings.threshold()) + " or more");
        }
        return Optional.empty();
    }
}
