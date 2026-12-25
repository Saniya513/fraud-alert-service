package io.github.saniya513.fraudalert.rules;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** The tunable limits, read from the fraud.rules section of application.yml. */
@Validated
@ConfigurationProperties(prefix = "fraud.rules")
public record FraudRulesProperties(
        @NotBlank String version,
        @NotNull ZoneId businessZone,
        @Valid @NotNull LargeAmount largeAmount,
        @Valid @NotNull RapidFire rapidFire,
        @Valid @NotNull BigFirstPayment bigFirstPayment,
        @Valid @NotNull DailyLimit dailyLimit,
        @Valid @NotNull JustUnderLimit justUnderLimit,
        @Valid @NotNull NewAccount newAccount) {

    public record LargeAmount(@NotNull BigDecimal threshold) { }

    public record RapidFire(int maxTransfers, @NotNull Duration window) { }

    public record BigFirstPayment(@NotNull BigDecimal threshold) { }

    public record DailyLimit(@NotNull BigDecimal limit) { }

    public record JustUnderLimit(@NotNull BigDecimal from, @NotNull BigDecimal to, int count, @NotNull Duration window) { }

    public record NewAccount(@NotNull Duration maxAge, @NotNull BigDecimal threshold) { }
}
