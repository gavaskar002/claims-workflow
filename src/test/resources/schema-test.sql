CREATE TABLE IF NOT EXISTS claim_decision_outbox (
    event_id CHAR(36) PRIMARY KEY,
    claim_id CHAR(36) NOT NULL,
    outcome VARCHAR(16) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    published_at TIMESTAMP(6)
);