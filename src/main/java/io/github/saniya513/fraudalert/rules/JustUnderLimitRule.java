package io.github.saniya513.fraudalert.rules;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Holds repeated transfers sitting just under the large amount threshold. Splitting a big sum into
 * pieces that each dodge a check is called structuring, and it is a classic money laundering sign.
 */
@Component
@Order(5)
public class JustUnderLimitRule implements FraudRule {

    private final FraudRulesProperties.JustUnderLimit settings;

    public JustUnderLimitRule(FraudRulesProperties properties) {
        this.settings = properties.justUnderLimit();
    }

    @Override public String code() { return "JUST_UNDER_LIMIT"; }
    @Override public Decision action() { return Decision.HOLD; }
    @Override public int points() { return 35; }

    @Override
    public String description() {
        return "Transfer number " + settings.count() + " in " + settings.window().toHours() + " hours between "
                + Money.format(settings.from()) + " and " + Money.format(settings.to());
    }

    @Override
    public Optional<RuleHit> evaluate(RuleContext context) {
        if (!inBand(context.transfer().amount())) {
            return Optional.empty();
        }
        long earlier = context.within(settings.window()).stream()
                .filter(PastTransfer::movedMoney)
                .filter(p -> inBand(p.amount()))
                .count();
        if (earlier + 1 >= settings.count()) {
            return hit((earlier + 1) + " transfers between " + Money.format(settings.from()) + " and "
                    + Money.format(settings.to()) + " in " + settings.window().toHours() + " hours");
        }
        return Optional.empty();
    }

    private boolean inBand(BigDecimal amount) {
        return amount.compareTo(settings.from()) >= 0 && amount.compareTo(settings.to()) <= 0;
    }
}
