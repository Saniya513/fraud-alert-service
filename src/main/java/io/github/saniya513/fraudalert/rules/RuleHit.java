package io.github.saniya513.fraudalert.rules;

/** A rule that fired: what it asks for, why, and how many risk points it adds. */
public record RuleHit(String code, Decision action, int points, String message) {
}
