package io.github.saniya513.fraudalert.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import io.github.saniya513.fraudalert.domain.Alert;
import io.github.saniya513.fraudalert.domain.AlertRepository;
import io.github.saniya513.fraudalert.domain.FraudCheck;
import io.github.saniya513.fraudalert.domain.FraudCheckRepository;
import io.github.saniya513.fraudalert.domain.Outcome;
import io.github.saniya513.fraudalert.rules.Decision;
import io.github.saniya513.fraudalert.rules.FraudRulesProperties;
import io.github.saniya513.fraudalert.rules.RuleContext;
import io.github.saniya513.fraudalert.rules.RuleEngine;
import io.github.saniya513.fraudalert.rules.Transfer;
import io.github.saniya513.fraudalert.rules.Verdict;

/** Judges transfers, saves every verdict, and keeps alerts in step with final outcomes. */
@Service
public class FraudCheckService {

    private static final Logger log = LoggerFactory.getLogger(FraudCheckService.class);
    private static final Duration HISTORY_WINDOW = Duration.ofHours(24);

    private final FraudCheckRepository checks;
    private final AlertRepository alerts;
    private final RuleEngine engine;
    private final FraudRulesProperties properties;
    private final TransactionTemplate tx;
    private final Clock clock;

    public FraudCheckService(FraudCheckRepository checks, AlertRepository alerts, RuleEngine engine,
                             FraudRulesProperties properties, TransactionTemplate tx, Clock clock) {
        this.checks = checks;
        this.alerts = alerts;
        this.engine = engine;
        this.properties = properties;
        this.tx = tx;
        this.clock = clock;
    }

    /**
     * Returns the verdict for a transfer. Asking again with the same transfer ID returns the saved
     * verdict, even when two identical requests race each other.
     */
    public CheckResult check(Transfer transfer) {
        String hash = RequestHash.of(transfer);
        Optional<CheckResult> earlier = findExisting(transfer.transferId(), hash);
        if (earlier.isPresent()) {
            return earlier.get();
        }
        try {
            return tx.execute(status -> judgeAndSave(transfer, hash));
        } catch (DataIntegrityViolationException raceLost) {
            // Another request for the same transfer committed first. Its answer is the answer.
            return findExisting(transfer.transferId(), hash).orElseThrow(() -> raceLost);
        }
    }

    private CheckResult judgeAndSave(Transfer transfer, String hash) {
        var history = checks.history(transfer.fromAccountId(),
                transfer.requestedAt().minus(HISTORY_WINDOW), transfer.requestedAt());
        boolean paidBefore = checks.hasPaidBefore(transfer.fromAccountId(), transfer.toAccountId(),
                transfer.requestedAt());
        var context = new RuleContext(transfer, history, paidBefore, properties.businessZone());

        Verdict verdict = engine.evaluate(context);
        // Microseconds: what PostgreSQL stores, so a retry returns exactly the same timestamp.
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var check = checks.saveAndFlush(new FraudCheck(transfer, hash, verdict, properties.version(), now));
        if (verdict.decision() != Decision.ALLOW) {
            alerts.save(new Alert(check, now));
        }
        log.info("Transfer {} judged {} with score {} ({} rules fired)", transfer.transferId(),
                verdict.decision().label(), verdict.riskScore(), verdict.hits().size());
        return CheckResult.from(check);
    }

    private Optional<CheckResult> findExisting(UUID transferId, String hash) {
        return tx.execute(status -> checks.findByTransferId(transferId).map(existing -> {
            if (!existing.getRequestHash().equals(hash)) {
                throw new ConflictException("Transfer details changed",
                        "Transfer " + transferId + " was already checked with different details.");
            }
            return CheckResult.from(existing);
        }));
    }

    public CheckResult get(UUID transferId) {
        return tx.execute(status -> checks.findByTransferId(transferId)
                .map(CheckResult::from)
                .orElseThrow(() -> new TransferNotFoundException(transferId)));
    }

    /** Records what finally happened. Reporting the same outcome twice is fine; changing it is not. */
    public CheckResult recordOutcome(UUID transferId, Outcome outcome, Instant decidedAt) {
        return tx.execute(status -> {
            var check = checks.findByTransferId(transferId)
                    .orElseThrow(() -> new TransferNotFoundException(transferId));
            if (check.getOutcome() != null && check.getOutcome() != outcome) {
                throw new ConflictException("Outcome already recorded",
                        "Transfer " + transferId + " is already " + check.getOutcome().label() + ".");
            }
            if (check.getOutcome() == null) {
                Instant at = decidedAt != null ? decidedAt : clock.instant();
                check.recordOutcome(outcome, at);
                alerts.findByCheck(check).ifPresent(alert -> alert.close(outcome, at));
                log.info("Transfer {} outcome {}", transferId, outcome.label());
            }
            return CheckResult.from(check);
        });
    }
}
