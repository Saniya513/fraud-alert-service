package io.github.saniya513.fraudalert.rules;

import java.util.List;

/** The engine's answer: the strictest action of the rules that fired, and the total risk points. */
public record Verdict(Decision decision, int riskScore, List<RuleHit> hits) {

    public Verdict {
        hits = List.copyOf(hits);
    }
}
