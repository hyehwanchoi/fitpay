CREATE TABLE payment (
    id               BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_key      VARCHAR(200) NOT NULL,
    order_no         VARCHAR(40)  NOT NULL,
    member_id        BIGINT       NOT NULL,
    amount           BIGINT       NOT NULL,
    canceled_amount  BIGINT       NOT NULL DEFAULT 0,
    canceling_amount BIGINT       NOT NULL DEFAULT 0,
    status           VARCHAR(30)  NOT NULL,
    -- 실패한 결제만 빼고 신청번호를 담는다. 신청 하나에 살아 있는 결제는 하나뿐이다.
    active_order_no  VARCHAR(40) GENERATED ALWAYS AS (IF(status = 'FAILED', NULL, order_no)) STORED,
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_payment_key UNIQUE (payment_key),
    CONSTRAINT uk_payment_active_order UNIQUE (active_order_no),
    CONSTRAINT ck_payment_cancel CHECK (canceled_amount + canceling_amount <= amount),
    INDEX idx_payment_status (status, updated_at)
);
