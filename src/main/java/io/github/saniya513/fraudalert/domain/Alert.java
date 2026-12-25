package io.github.saniya513.fraudalert.domain;

import java.time.Instant;

import io.github.saniya513.fraudalert.rules.Decision;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** Opened when a transfer is held or rejected, closed once its outcome is known. */
@Entity
@Table(name = "alerts")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "check_id")
    private FraudCheck check;

    @Column(nullable = false)
    private Decision severity;

    @Column(nullable = false)
    private AlertStatus status;

    private Outcome outcome;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    protected Alert() { }

    public Alert(FraudCheck check, Instant openedAt) {
        if (check.getDecision() == Decision.ALLOW) {
            throw new IllegalArgumentException("Allowed transfers don't open alerts");
        }
        this.check = check;
        this.severity = check.getDecision();
        this.status = AlertStatus.OPEN;
        this.openedAt = openedAt;
    }

    public void close(Outcome outcome, Instant at) {
        this.status = AlertStatus.CLOSED;
        this.outcome = outcome;
        this.closedAt = at;
    }

    public Long getId() { return id; }
    public FraudCheck getCheck() { return check; }
    public Decision getSeverity() { return severity; }
    public AlertStatus getStatus() { return status; }
    public Outcome getOutcome() { return outcome; }
    public Instant getOpenedAt() { return openedAt; }
    public Instant getClosedAt() { return closedAt; }
}
