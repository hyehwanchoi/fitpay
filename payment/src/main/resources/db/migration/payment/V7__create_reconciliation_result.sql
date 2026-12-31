CREATE TABLE reconciliation_result (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    target_date DATE         NOT NULL,
    payment_key VARCHAR(200) NOT NULL,
    type        VARCHAR(20)  NOT NULL,
    ours        VARCHAR(100) NULL,
    pg          VARCHAR(100) NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_reconciliation UNIQUE (target_date, payment_key, type)
);
