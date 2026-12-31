CREATE TABLE wallet (
    member_id  BIGINT      NOT NULL PRIMARY KEY,
    balance    BIGINT      NOT NULL DEFAULT 0,
    held       BIGINT      NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT ck_wallet_balance CHECK (balance >= 0 AND held >= 0 AND balance >= held)
);

-- 원장. 더하기만 하고 고치거나 지우지 않는다.
CREATE TABLE wallet_ledger (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id      BIGINT       NOT NULL,
    tx_id          VARCHAR(250) NOT NULL,
    type           VARCHAR(20)  NOT NULL,
    amount         BIGINT       NOT NULL,
    balance_after  BIGINT       NOT NULL,
    original_tx_id VARCHAR(250) NULL,
    trace_id       VARCHAR(64)  NULL,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_ledger_tx UNIQUE (tx_id),
    INDEX idx_ledger_member (member_id, id)
);
