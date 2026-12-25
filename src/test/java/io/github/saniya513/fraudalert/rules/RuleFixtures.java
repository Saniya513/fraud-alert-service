package io.github.saniya513.fraudalert.rules;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Builds rule settings, transfers and history for unit tests. Same limits as application.yml. */
final class RuleFixtures {

    static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    /** 2:05 pm in Toronto on a weekday. */
    static final Instant NOW = Instant.parse("2027-02-03T19:05:00Z");

    private RuleFixtures() { }

    static FraudRulesProperties properties() {
        return new FraudRulesProperties("test", TORONTO,
                new FraudRulesProperties.LargeAmount(money("10000.00")),
                new FraudRulesProperties.RapidFire(5, Duration.ofMinutes(10)),
                new FraudRulesProperties.BigFirstPayment(money("3000.00")),
                new FraudRulesProperties.DailyLimit(money("25000.00")),
                new FraudRulesProperties.JustUnderLimit(money("9000.00"), money("9999.99"), 3, Duration.ofHours(24)),
                new FraudRulesProperties.NewAccount(Duration.ofDays(7), money("2000.00")));
    }

    static BigDecimal money(String amount) {
        return new BigDecimal(amount);
    }

    static Transfer transfer(String amount) {
        return transfer(amount, NOW.minus(Duration.ofDays(365)));
    }

    static Transfer transfer(String amount, Instant accountOpenedAt) {
        return new Transfer(UUID.randomUUID(), "acc-from", "acc-to", "user-1", money(amount), "CAD", NOW, accountOpenedAt);
    }

    static PastTransfer past(String amount, Duration ago) {
        return new PastTransfer("acc-other", money(amount), NOW.minus(ago), true);
    }

    static PastTransfer pastNoMoneyMoved(String amount, Duration ago) {
        return new PastTransfer("acc-other", money(amount), NOW.minus(ago), false);
    }

    static Context context(Transfer t) {
        return new Context(t);
    }

    /** Small builder so tests read like sentences. */
    static final class Context {
        private final Transfer transfer;
        private final List<PastTransfer> history = new ArrayList<>();
        private boolean paidBefore = true;

        private Context(Transfer transfer) {
            this.transfer = transfer;
        }

        Context with(PastTransfer... past) {
            history.addAll(List.of(past));
            return this;
        }

        Context newReceiver() {
            paidBefore = false;
            return this;
        }

        RuleContext build() {
            return new RuleContext(transfer, history, paidBefore, TORONTO);
        }
    }
}
