package io.github.saniya513.fraudalert.rules;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * An earlier transfer from the same account, already judged by this service.
 *
 * @param movedMoney false when it was rejected or later reversed, so it doesn't count toward totals
 */
public record PastTransfer(String toAccountId, BigDecimal amount, Instant requestedAt, boolean movedMoney) {
}
