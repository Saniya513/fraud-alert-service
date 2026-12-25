package io.github.saniya513.fraudalert.rules;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Rejects a transfer that would take today's total sent over the daily limit. */
@Component
@Order(4)
public class DailyLimitRule implements FraudRule {

    private final FraudRulesProperties.DailyLimit settings;

    public DailyLimitRule(FraudRulesProperties properties) {
        this.settings = properties.dailyLimit();
    }

    @Override public String code() { return "DAILY_LIMIT"; }
    @Override public Decision action() { return Decision.REJECT; }
    @Override public int points() { return 100; }

    @Override
    public String description() {
        return "Would take today's total sent over " + Money.format(settings.limit());
    }

    @Override
    public Optional<RuleHit> evaluate(RuleContext context) {
        BigDecimal sentToday = Money.sum(context.sameDay().stream()
                .filter(PastTransfer::movedMoney)
                .map(PastTransfer::amount)
                .toList());
        BigDecimal total = sentToday.add(context.transfer().amount());
        if (total.compareTo(settings.limit()) > 0) {
            return hit("Today's total would be " + Money.format(total) + ", over the "
                    + Money.format(settings.limit()) + " daily limit");
        }
        return Optional.empty();
    }
}
