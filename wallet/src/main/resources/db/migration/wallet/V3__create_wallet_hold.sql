CREATE TABLE wallet_hold (
    order_line_id BIGINT      NOT NULL PRIMARY KEY,
    member_id     BIGINT      NOT NULL,
    amount        BIGINT      NOT NULL,
    forfeited     BIGINT      NOT NULL DEFAULT 0,
    status        VARCHAR(20) NOT NULL, -- HELD, SETTLED
    created_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_wallet_hold_member (member_id, status)
);
