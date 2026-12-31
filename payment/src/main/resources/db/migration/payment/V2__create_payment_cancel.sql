CREATE TABLE payment_cancel (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    cancel_key  VARCHAR(40)  NOT NULL,
    payment_key VARCHAR(200) NOT NULL,
    amount      BIGINT       NOT NULL,
    reason      VARCHAR(200) NOT NULL,
    status      VARCHAR(30)  NOT NULL, -- REQUESTED, DONE, REJECTED
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_payment_cancel_key UNIQUE (cancel_key),
    INDEX idx_payment_cancel_status (status, created_at)
);
