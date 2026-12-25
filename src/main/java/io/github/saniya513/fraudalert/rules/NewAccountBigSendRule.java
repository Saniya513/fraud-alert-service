package io.github.saniya513.fraudalert.rules;

import java.time.Duration;
import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Holds a big transfer from an account that was opened only days ago. */
@Component
@Order(6)
public class NewAccountBigSendRule implements FraudRule {

    private final FraudRulesProperties.NewAccount settings;

    public NewAccountBigSendRule(FraudRulesProperties properties) {
        this.settings = properties.newAccount();
    }

    @Override public String code() { return "NEW_ACCOUNT_BIG_SEND"; }
    @Override public Decision action() { return Decision.HOLD; }
    @Override public int points() { return 25; }

    @Override
    public String description() {
        return "Sending account under " + settings.maxAge().toDays() + " days old and "
                + Money.format(settings.threshold()) + " or more";
    }

    @Override
    public Optional<RuleHit> evaluate(RuleContext context) {
        var transfer = context.transfer();
        Duration age = Duration.between(transfer.fromAccountOpenedAt(), transfer.requestedAt());
        if (age.compareTo(settings.maxAge()) < 0 && transfer.amount().compareTo(settings.threshold()) >= 0) {
            long days = Math.max(0, age.toDays());
            return hit("Sending account is " + days + (days == 1 ? " day" : " days") + " old");
        }
        return Optional.empty();
    }
}
