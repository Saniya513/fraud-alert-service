package io.github.saniya513.fraudalert.rules;

import com.fasterxml.jackson.annotation.JsonProperty;

/** The verdict on a transfer. Declared from mildest to strictest, so the strictest is the largest. */
public enum Decision {
    @JsonProperty("Allow") ALLOW,
    @JsonProperty("Hold") HOLD,
    @JsonProperty("Reject") REJECT;

    public Decision strictest(Decision other) {
        return other.compareTo(this) > 0 ? other : this;
    }

    /** The word used in JSON and in the database. */
    public String label() {
        return switch (this) {
            case ALLOW -> "Allow";
            case HOLD -> "Hold";
            case REJECT -> "Reject";
        };
    }

    public static Decision fromLabel(String label) {
        for (Decision d : values()) {
            if (d.label().equals(label)) {
                return d;
            }
        }
        throw new IllegalArgumentException("Unknown decision: " + label);
    }
}
