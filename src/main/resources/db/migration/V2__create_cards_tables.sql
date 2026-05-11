-- V2__create_cards_tables.sql
-- card_batches: tracks each TXT file upload
-- cards: stores individual encrypted card numbers

-- ===== CARD BATCHES =====
-- Each TXT file upload creates one batch
-- Allows tracking status of async processing via Kafka
CREATE TABLE card_batches (
    id           BIGINT          NOT NULL AUTO_INCREMENT,
    batch_name   VARCHAR(100)    NOT NULL,   -- from header: LOTE0001
    batch_date   DATE            NOT NULL,   -- from header: 20180524
    total_cards  INT             NOT NULL DEFAULT 0,
    status       VARCHAR(50)     NOT NULL DEFAULT 'PENDING',
    -- PENDING   → file received, waiting Kafka processing
    -- PROCESSING → Kafka consumer is working
    -- COMPLETED  → all cards saved successfully
    -- FAILED     → error during processing
    created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by   BIGINT          NOT NULL,   -- which user uploaded the file

    CONSTRAINT pk_card_batches PRIMARY KEY (id),
    CONSTRAINT uk_card_batches_name UNIQUE (batch_name),
    CONSTRAINT fk_card_batches_user FOREIGN KEY (created_by) REFERENCES users(id)
);

-- ===== CARDS =====
-- Each row is one card number from a batch or single insertion
-- card_number is encrypted with AES-256 before storing
-- card_hash is a SHA-256 hash used for fast lookup without decrypting
CREATE TABLE cards (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    card_identifier VARCHAR(20)     NOT NULL,   -- line identifier from TXT: C1, C2...
    card_number     VARCHAR(500)    NOT NULL,   -- AES-256 encrypted card number
    card_hash       VARCHAR(64)     NOT NULL,   -- SHA-256 hash for fast lookup
    batch_id        BIGINT,                     -- null if inserted individually
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      BIGINT          NOT NULL,

    CONSTRAINT pk_cards PRIMARY KEY (id),
    CONSTRAINT uk_cards_hash UNIQUE (card_hash),        -- prevents duplicates
    CONSTRAINT fk_cards_batch FOREIGN KEY (batch_id) REFERENCES card_batches(id),
    CONSTRAINT fk_cards_user FOREIGN KEY (created_by) REFERENCES users(id)
);

-- Index for fast card lookup by hash
-- Instead of decrypting all cards, we hash the input and compare
CREATE INDEX idx_cards_hash ON cards(card_hash);
CREATE INDEX idx_cards_batch ON cards(batch_id);
