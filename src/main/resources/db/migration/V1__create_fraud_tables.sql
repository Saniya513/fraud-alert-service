-- Every transfer this service has judged. The Money Transfer app's database is never read:
-- this table is the history the rapid fire, first payment and daily limit rules look at.
CREATE TABLE fraud_checks (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    transfer_id            UUID           NOT NULL,
    request_hash           VARCHAR(64)    NOT NULL,
    from_account_id        VARCHAR(64)    NOT NULL,
    to_account_id          VARCHAR(64)    NOT NULL,
    sender_user_id         VARCHAR(64)    NOT NULL,
    amount                 NUMERIC(18, 2) NOT NULL CHECK (amount > 0),
    currency               VARCHAR(3)     NOT NULL,
    requested_at           TIMESTAMPTZ    NOT NULL,
    from_account_opened_at TIMESTAMPTZ    NOT NULL,
    decision               VARCHAR(10)    NOT NULL CHECK (decision IN ('Allow', 'Hold', 'Reject')),
    risk_score             INT            NOT NULL CHECK (risk_score BETWEEN 0 AND 100),
    rule_set_version       VARCHAR(20)    NOT NULL,
    outcome                VARCHAR(10)    CHECK (outcome IN ('Completed', 'Reversed')),
    outcome_at             TIMESTAMPTZ,
    checked_at             TIMESTAMPTZ    NOT NULL,
    -- One check per transfer: this is what makes a retried request safe.
    CONSTRAINT uq_fraud_checks_transfer UNIQUE (transfer_id)
);

-- The history query: one account's transfers in a time window.
CREATE INDEX ix_fraud_checks_from_requested ON fraud_checks (from_account_id, requested_at);
-- "Has this account paid this receiver before?"
CREATE INDEX ix_fraud_checks_from_to ON fraud_checks (from_account_id, to_account_id);

-- Why a transfer was held or rejected, one row per rule that fired.
CREATE TABLE check_reasons (
    id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    check_id  BIGINT       NOT NULL REFERENCES fraud_checks (id) ON DELETE CASCADE,
    position  INT          NOT NULL,
    rule_code VARCHAR(40)  NOT NULL,
    message   VARCHAR(300) NOT NULL,
    points    INT          NOT NULL
);

CREATE INDEX ix_check_reasons_check ON check_reasons (check_id);
CREATE INDEX ix_check_reasons_rule ON check_reasons (rule_code);

-- Opened for every Hold or Reject, closed when an admin decides in the Money Transfer app.
CREATE TABLE alerts (
    id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    check_id  BIGINT      NOT NULL REFERENCES fraud_checks (id) ON DELETE CASCADE,
    severity  VARCHAR(10) NOT NULL CHECK (severity IN ('Hold', 'Reject')),
    status    VARCHAR(10) NOT NULL CHECK (status IN ('Open', 'Closed')),
    outcome   VARCHAR(10) CHECK (outcome IN ('Completed', 'Reversed')),
    opened_at TIMESTAMPTZ NOT NULL,
    closed_at TIMESTAMPTZ,
    CONSTRAINT uq_alerts_check UNIQUE (check_id)
);

CREATE INDEX ix_alerts_status ON alerts (status);
