package io.github.saniya513.fraudalert.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

/** What finally happened to a transfer, reported by the Money Transfer app. */
public enum Outcome {
    @JsonProperty("Completed") COMPLETED("Completed"),
    @JsonProperty("Reversed") REVERSED("Reversed");

    private final String label;

    Outcome(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Outcome fromLabel(String label) {
        for (Outcome o : values()) {
            if (o.label.equals(label)) {
                return o;
            }
        }
        throw new IllegalArgumentException("Unknown outcome: " + label);
    }
}
