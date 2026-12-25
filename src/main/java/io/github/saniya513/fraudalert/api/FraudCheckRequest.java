package io.github.saniya513.fraudalert.api;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import io.github.saniya513.fraudalert.rules.Transfer;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The transfer the Money Transfer app wants judged. Field names match the agreed contract. */
public record FraudCheckRequest(
        @Schema(description = "The Money Transfer app's transfer ID. Also the idempotency key.")
        @NotNull UUID transferId,
        @NotBlank @Size(max = 64) String fromAccountId,
        @NotBlank @Size(max = 64) String toAccountId,
        @NotBlank @Size(max = 64) String senderUserId,
        @Schema(example = "4250.00")
        @NotNull @DecimalMin("0.01") @Digits(integer = 16, fraction = 2) BigDecimal amount,
        @Schema(example = "CAD")
        @NotNull @Pattern(regexp = "[A-Z]{3}", message = "must be a three-letter currency code") String currency,
        @NotNull OffsetDateTime requestedAt,
        @NotNull OffsetDateTime fromAccountOpenedAt) {

    Transfer toTransfer() {
        return new Transfer(transferId, fromAccountId, toAccountId, senderUserId, amount, currency,
                requestedAt.toInstant(), fromAccountOpenedAt.toInstant());
    }
}
