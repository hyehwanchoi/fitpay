-- PG가 준 거래 파일을 그대로 옮겨 담는다.
CREATE TABLE pg_transaction (
    target_date DATE         NOT NULL,
    payment_key VARCHAR(200) NOT NULL,
    amount      BIGINT       NOT NULL,
    status      VARCHAR(30)  NOT NULL,
    PRIMARY KEY (target_date, payment_key)
);

-- 읽지 못해 건너뛴 줄
CREATE TABLE batch_skip_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    job_name   VARCHAR(100) NOT NULL,
    content    VARCHAR(1000) NOT NULL,
    reason     VARCHAR(500) NOT NULL,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);
