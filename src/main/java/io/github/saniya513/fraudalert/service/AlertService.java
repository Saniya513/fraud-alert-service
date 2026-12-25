package io.github.saniya513.fraudalert.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.saniya513.fraudalert.domain.AlertRepository;
import io.github.saniya513.fraudalert.domain.AlertStatus;
import io.github.saniya513.fraudalert.domain.CheckReason;
import io.github.saniya513.fraudalert.domain.Outcome;
import io.github.saniya513.fraudalert.rules.Decision;

@Service
public class AlertService {

    public record AlertView(
            long id,
            UUID transferId,
            String fromAccountId,
            String toAccountId,
            java.math.BigDecimal amount,
            Decision severity,
            int riskScore,
            List<String> ruleCodes,
            AlertStatus status,
            Outcome outcome,
            Instant openedAt,
            Instant closedAt) { }

    private final AlertRepository alerts;

    public AlertService(AlertRepository alerts) {
        this.alerts = alerts;
    }

    @Transactional(readOnly = true)
    public Page<AlertView> list(AlertStatus status, int page, int size) {
        return alerts.findByStatusRiskiestFirst(status, PageRequest.of(page, size)).map(a -> {
            var c = a.getCheck();
            return new AlertView(a.getId(), c.getTransferId(), c.getFromAccountId(), c.getToAccountId(),
                    c.getAmount(), a.getSeverity(), c.getRiskScore(),
                    c.getReasons().stream().map(CheckReason::getRuleCode).toList(),
                    a.getStatus(), a.getOutcome(), a.getOpenedAt(), a.getClosedAt());
        });
    }
}
