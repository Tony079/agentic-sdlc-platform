CREATE TABLE card_product (
    min_score    INT            PRIMARY KEY,
    card_type    VARCHAR(20),
    credit_limit NUMERIC(12, 2),
    decision     VARCHAR(30)    NOT NULL
);

INSERT INTO card_product (min_score, card_type, credit_limit, decision) VALUES
    (500, 'PLATINUM', 40000.00, 'APPROVED'),
    (300, 'GOLD',     20000.00, 'APPROVED'),
    (150, 'VISA',     10000.00, 'APPROVED'),
    (0,   NULL,       NULL,     'ADDITIONAL_DOCS_REQUIRED');

CREATE TABLE application_decision (
    application_id UUID                     PRIMARY KEY,
    customer_id    UUID                     NOT NULL,
    credit_score   INT                      NOT NULL,
    decision       VARCHAR(30)              NOT NULL,
    reason         VARCHAR(200),
    decided_at     TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE credit_card (
    card_id          UUID                     PRIMARY KEY,
    application_id   UUID                     NOT NULL,
    customer_id      UUID                     NOT NULL,
    card_number_enc  VARCHAR(256)             NOT NULL,
    card_number_hash VARCHAR(64)              NOT NULL,
    masked_number    VARCHAR(19)              NOT NULL,
    card_type        VARCHAR(20)              NOT NULL,
    credit_limit     NUMERIC(12, 2)           NOT NULL,
    expiry_date      DATE                     NOT NULL,
    status           VARCHAR(20)              NOT NULL,
    issued_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    activated_at     TIMESTAMP WITH TIME ZONE,
    version          INT                      NOT NULL DEFAULT 0,
    CONSTRAINT uk_card_application UNIQUE (application_id),
    CONSTRAINT uk_card_number_hash UNIQUE (card_number_hash)
);

CREATE INDEX idx_credit_card_customer ON credit_card (customer_id);

CREATE TABLE outbox_event (
    event_id     UUID                     PRIMARY KEY,
    aggregate_id VARCHAR(64)              NOT NULL,
    topic        VARCHAR(100)             NOT NULL,
    event_type   VARCHAR(100)             NOT NULL,
    payload      TEXT                     NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    published    BOOLEAN                  NOT NULL DEFAULT FALSE,
    published_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_outbox_pending ON outbox_event (published, created_at);

CREATE TABLE processed_event (
    event_id     UUID                     PRIMARY KEY,
    event_type   VARCHAR(100)             NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);
