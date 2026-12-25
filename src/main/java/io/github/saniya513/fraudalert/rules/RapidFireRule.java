package io.github.saniya513.fraudalert.rules;

import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Holds a transfer when the account has already sent the maximum number in the time window. */
@Component
@Order(2)
public class RapidFireRule implements FraudRule {

    private final FraudRulesProperties.RapidFire settings;

    public RapidFireRule(FraudRulesProperties properties) {
        this.settings = properties.rapidFire();
    }

    @Override public String code() { return "RAPID_FIRE"; }
    @Override public Decision action() { return Decision.HOLD; }
    @Override public int points() { return 30; }

    @Override
    public String description() {
        return "More than " + settings.maxTransfers() + " transfers from one account in "
                + settings.window().toMinutes() + " minutes";
    }

    @Override
    public Optional<RuleHit> evaluate(RuleContext context) {
        // Every attempt counts, even held or rejected ones: trying again and again is the signal.
        int earlier = context.within(settings.window()).size();
        if (earlier >= settings.maxTransfers()) {
            return hit("Transfer number " + (earlier + 1) + " from this account in "
                    + settings.window().toMinutes() + " minutes");
        }
        return Optional.empty();
    }
}
