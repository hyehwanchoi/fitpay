-- 결제 상태가 바뀐 이력. 더하기만 한다.
CREATE TABLE payment_status_history (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_key VARCHAR(200) NOT NULL,
    from_status VARCHAR(30)  NOT NULL,
    to_status   VARCHAR(30)  NOT NULL,
    reason      VARCHAR(100) NOT NULL,
    actor       VARCHAR(40)  NOT NULL, -- SYSTEM, MEMBER:7, ADMIN:1
    trace_id    VARCHAR(64)  NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_payment_history (payment_key, id)
);

-- PG와 주고받은 기록. 카드번호와 비밀 키는 넣지 않는다.
CREATE TABLE pg_api_log (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_key  VARCHAR(200) NOT NULL,
    api          VARCHAR(20)  NOT NULL, -- APPROVE, CANCEL, GET
    http_status  INT          NULL,
    result       VARCHAR(20)  NOT NULL, -- SUCCESS, REJECTED, UNKNOWN
    pg_code      VARCHAR(100) NULL,
    latency_ms   BIGINT       NOT NULL,
    trace_id     VARCHAR(64)  NULL,
    requested_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_pg_api_log_key (payment_key, id),
    INDEX idx_pg_api_log_time (requested_at)
);
