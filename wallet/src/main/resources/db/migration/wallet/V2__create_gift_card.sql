CREATE TABLE gift_card (
    id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code        VARCHAR(50) NOT NULL,
    amount      BIGINT      NOT NULL,
    status      VARCHAR(20) NOT NULL, -- ISSUED, REDEEMED, EXPIRED
    expires_at  DATETIME(6) NOT NULL,
    redeemed_by BIGINT      NULL,
    CONSTRAINT uk_gift_card_code UNIQUE (code),
    INDEX idx_gift_card_expire (status, expires_at)
);
