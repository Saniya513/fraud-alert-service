package io.github.saniya513.fraudalert.domain;

import io.github.saniya513.fraudalert.rules.Decision;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Stores enums as the same words used in the JSON, such as Hold and Reversed. */
public final class LabelConverters {

    private LabelConverters() { }

    @Converter(autoApply = true)
    public static class DecisionConverter implements AttributeConverter<Decision, String> {
        @Override public String convertToDatabaseColumn(Decision d) { return d == null ? null : d.label(); }
        @Override public Decision convertToEntityAttribute(String s) { return s == null ? null : Decision.fromLabel(s); }
    }

    @Converter(autoApply = true)
    public static class OutcomeConverter implements AttributeConverter<Outcome, String> {
        @Override public String convertToDatabaseColumn(Outcome o) { return o == null ? null : o.label(); }
        @Override public Outcome convertToEntityAttribute(String s) { return s == null ? null : Outcome.fromLabel(s); }
    }

    @Converter(autoApply = true)
    public static class AlertStatusConverter implements AttributeConverter<AlertStatus, String> {
        @Override public String convertToDatabaseColumn(AlertStatus a) { return a == null ? null : a.label(); }
        @Override public AlertStatus convertToEntityAttribute(String s) { return s == null ? null : AlertStatus.fromLabel(s); }
    }
}
