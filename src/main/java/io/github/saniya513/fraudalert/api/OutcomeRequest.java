package io.github.saniya513.fraudalert.api;

import java.time.OffsetDateTime;

import io.github.saniya513.fraudalert.domain.Outcome;

import jakarta.validation.constraints.NotNull;

/** Sent after an admin approves (Completed) or rejects (Reversed) a held transfer. */
public record OutcomeRequest(@NotNull Outcome status, OffsetDateTime decidedAt) {
}
