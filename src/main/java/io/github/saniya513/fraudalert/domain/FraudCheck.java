package io.github.saniya513.fraudalert.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import io.github.saniya513.fraudalert.rules.Decision;
import io.github.saniya513.fraudalert.rules.RuleHit;
import io.github.saniya513.fraudalert.rules.Transfer;
import io.github.saniya513.fraudalert.rules.Verdict;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/** One judged transfer: what was asked, what was decided, why, and what finally happened. */
@Entity
@Table(name = "fraud_checks")
public class FraudCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transfer_id", nullable = false, unique = true)
    private UUID transferId;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(name = "from_account_id", nullable = false)
    private String fromAccountId;

    @Column(name = "to_account_id", nullable = false)
    private String toAccountId;

    @Column(name = "sender_user_id", nullable = false)
    private String senderUserId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "from_account_opened_at", nullable = false)
    private Instant fromAccountOpenedAt;

    @Column(nullable = false)
    private Decision decision;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Column(name = "rule_set_version", nullable = false)
    private String ruleSetVersion;

    private Outcome outcome;

    @Column(name = "outcome_at")
    private Instant outcomeAt;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    @OneToMany(mappedBy = "check", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<CheckReason> reasons = new ArrayList<>();

    protected FraudCheck() { }

    public FraudCheck(Transfer t, String requestHash, Verdict verdict, String ruleSetVersion, Instant checkedAt) {
        this.transferId = t.transferId();
        this.requestHash = requestHash;
        this.fromAccountId = t.fromAccountId();
        this.toAccountId = t.toAccountId();
        this.senderUserId = t.senderUserId();
        this.amount = t.amount();
        this.currency = t.currency();
        this.requestedAt = t.requestedAt();
        this.fromAccountOpenedAt = t.fromAccountOpenedAt();
        this.decision = verdict.decision();
        this.riskScore = verdict.riskScore();
        this.ruleSetVersion = ruleSetVersion;
        this.checkedAt = checkedAt;
        int position = 0;
        for (RuleHit hit : verdict.hits()) {
            reasons.add(new CheckReason(this, position++, hit.code(), hit.message(), hit.points()));
        }
    }

    public void recordOutcome(Outcome outcome, Instant at) {
        this.outcome = outcome;
        this.outcomeAt = at;
    }

    public Long getId() { return id; }
    public UUID getTransferId() { return transferId; }
    public String getRequestHash() { return requestHash; }
    public String getFromAccountId() { return fromAccountId; }
    public String getToAccountId() { return toAccountId; }
    public BigDecimal getAmount() { return amount; }
    public Instant getRequestedAt() { return requestedAt; }
    public Decision getDecision() { return decision; }
    public int getRiskScore() { return riskScore; }
    public String getRuleSetVersion() { return ruleSetVersion; }
    public Outcome getOutcome() { return outcome; }
    public Instant getCheckedAt() { return checkedAt; }
    public List<CheckReason> getReasons() { return reasons; }
}
