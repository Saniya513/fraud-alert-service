package io.github.saniya513.fraudalert.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum AlertStatus {
    @JsonProperty("Open") OPEN("Open"),
    @JsonProperty("Closed") CLOSED("Closed");

    private final String label;

    AlertStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static AlertStatus fromLabel(String label) {
        for (AlertStatus s : values()) {
            if (s.label.equalsIgnoreCase(label)) {
                return s;
            }
        }
        throw new IllegalArgumentException("Unknown alert status: " + label);
    }
}
