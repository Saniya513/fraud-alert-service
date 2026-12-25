package io.github.saniya513.fraudalert.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.github.saniya513.fraudalert.domain.FraudCheck;
import io.github.saniya513.fraudalert.domain.Outcome;
import io.github.saniya513.fraudalert.rules.Decision;

/** A saved verdict, copied out of the database so it can be used after the transaction ends. */
public record CheckResult(
        UUID transferId,
        Decision decision,
        int riskScore,
        List<Reason> reasons,
        String ruleSetVersion,
        Instant checkedAt,
        Outcome outcome) {

    public record Reason(String code, String message) { }

    static CheckResult from(FraudCheck c) {
        return new CheckResult(c.getTransferId(), c.getDecision(), c.getRiskScore(),
                c.getReasons().stream().map(r -> new Reason(r.getRuleCode(), r.getMessage())).toList(),
                c.getRuleSetVersion(), c.getCheckedAt(), c.getOutcome());
    }
}
