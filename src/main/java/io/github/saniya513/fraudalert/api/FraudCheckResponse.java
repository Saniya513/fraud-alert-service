package io.github.saniya513.fraudalert.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.github.saniya513.fraudalert.domain.Outcome;
import io.github.saniya513.fraudalert.rules.Decision;
import io.github.saniya513.fraudalert.service.CheckResult;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FraudCheckResponse(
        UUID transferId,
        Decision decision,
        int riskScore,
        List<Reason> reasons,
        String ruleSetVersion,
        Instant checkedAt,
        Outcome outcome) {

    public record Reason(String code, String message) { }

    static FraudCheckResponse from(CheckResult r) {
        return new FraudCheckResponse(r.transferId(), r.decision(), r.riskScore(),
                r.reasons().stream().map(x -> new Reason(x.code(), x.message())).toList(),
                r.ruleSetVersion(), r.checkedAt(), r.outcome());
    }
}
