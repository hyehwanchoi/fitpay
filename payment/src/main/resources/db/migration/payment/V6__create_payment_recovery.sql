-- 자동으로 해결하지 못해 사람이 봐야 하는 결제
CREATE TABLE payment_recovery (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_key VARCHAR(200) NOT NULL,
    amount      BIGINT       NOT NULL,
    reason      VARCHAR(100) NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_payment_recovery (status, created_at)
);
