package io.github.saniya513.fraudalert.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "check_reasons")
public class CheckReason {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "check_id")
    private FraudCheck check;

    @Column(nullable = false)
    private int position;

    @Column(name = "rule_code", nullable = false)
    private String ruleCode;

    @Column(nullable = false)
    private String message;

    @Column(nullable = false)
    private int points;

    protected CheckReason() { }

    CheckReason(FraudCheck check, int position, String ruleCode, String message, int points) {
        this.check = check;
        this.position = position;
        this.ruleCode = ruleCode;
        this.message = message;
        this.points = points;
    }

    public String getRuleCode() { return ruleCode; }
    public String getMessage() { return message; }
    public int getPoints() { return points; }
    public int getPosition() { return position; }
}
