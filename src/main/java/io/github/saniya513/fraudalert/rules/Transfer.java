package io.github.saniya513.fraudalert.rules;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The transfer being judged, as the rules see it. */
public record Transfer(
        UUID transferId,
        String fromAccountId,
        String toAccountId,
        String senderUserId,
        BigDecimal amount,
        String currency,
        Instant requestedAt,
        Instant fromAccountOpenedAt) {
}
