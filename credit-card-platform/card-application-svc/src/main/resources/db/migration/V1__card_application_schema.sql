CREATE TABLE customer (
    customer_id   UUID                     PRIMARY KEY,
    first_name    VARCHAR(50)              NOT NULL,
    last_name     VARCHAR(50)              NOT NULL,
    date_of_birth DATE                     NOT NULL,
    email         VARCHAR(100)             NOT NULL,
    mobile        VARCHAR(15)              NOT NULL,
    address_line  VARCHAR(200)             NOT NULL,
    city          VARCHAR(50)              NOT NULL,
    country       VARCHAR(2)               NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_customer_email UNIQUE (email)
);

CREATE TABLE employment_detail (
    employment_id        UUID           PRIMARY KEY,
    customer_id          UUID           NOT NULL REFERENCES customer (customer_id),
    employment_type      VARCHAR(20)    NOT NULL,
    employer_name        VARCHAR(100),
    annual_salary        NUMERIC(14, 2) NOT NULL CHECK (annual_salary >= 0),
    existing_cards_count INT            NOT NULL DEFAULT 0 CHECK (existing_cards_count >= 0)
);

CREATE TABLE identity_document (
    document_id          UUID         PRIMARY KEY,
    customer_id          UUID         NOT NULL REFERENCES customer (customer_id),
    document_type        VARCHAR(20)  NOT NULL,
    document_number_enc  VARCHAR(256) NOT NULL,
    document_number_hash VARCHAR(64)  NOT NULL,
    CONSTRAINT uk_identity_document UNIQUE (document_type, document_number_hash)
);

CREATE TABLE card_application (
    application_id     UUID                     PRIMARY KEY,
    customer_id        UUID                     NOT NULL REFERENCES customer (customer_id),
    status             VARCHAR(30)              NOT NULL,
    credit_score       INT,
    card_type          VARCHAR(20),
    credit_limit       NUMERIC(12, 2),
    masked_card_number VARCHAR(19),
    decision_reason    VARCHAR(200),
    version            INT                      NOT NULL DEFAULT 0,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at         TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_card_application_customer ON card_application (customer_id);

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
