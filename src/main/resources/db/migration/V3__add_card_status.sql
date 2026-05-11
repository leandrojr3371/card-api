-- V3__add_card_status.sql
-- Adds status column to cards table
-- Financial systems never delete cards — status tracks lifecycle
--
-- ACTIVE    → card is valid, transactions authorized
-- BLOCKED   → card blocked due to fraud or theft — can be unblocked
-- CANCELLED → card cancelled by the holder — permanent

ALTER TABLE cards
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';

-- Index for filtering cards by status
-- Useful for reporting: how many blocked cards? how many active?
CREATE INDEX idx_cards_status ON cards(status);
