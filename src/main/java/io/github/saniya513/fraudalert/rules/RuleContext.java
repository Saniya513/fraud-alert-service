package io.github.saniya513.fraudalert.rules;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/**
 * Everything a rule may look at: the transfer, the sending account's last 24 hours, and whether it
 * has ever sent money to this receiver before. Loaded once, so rules never touch the database.
 */
public record RuleContext(
        Transfer transfer,
        List<PastTransfer> last24Hours,
        boolean hasPaidReceiverBefore,
        ZoneId businessZone) {

    public RuleContext {
        last24Hours = List.copyOf(last24Hours);
    }

    // Earlier checks with the very same timestamp still count: two transfers can share a
    // second, and the one being judged isn't saved yet, so it can't count itself.

    /** Past transfers within the given time before this one. */
    public List<PastTransfer> within(Duration window) {
        Instant from = transfer.requestedAt().minus(window);
        return last24Hours.stream()
                .filter(p -> !p.requestedAt().isBefore(from) && !p.requestedAt().isAfter(transfer.requestedAt()))
                .toList();
    }

    /** Past transfers on the same calendar day as this one, in the bank's time zone. */
    public List<PastTransfer> sameDay() {
        var day = transfer.requestedAt().atZone(businessZone).toLocalDate();
        return last24Hours.stream()
                .filter(p -> p.requestedAt().atZone(businessZone).toLocalDate().equals(day))
                .filter(p -> !p.requestedAt().isAfter(transfer.requestedAt()))
                .toList();
    }
}
