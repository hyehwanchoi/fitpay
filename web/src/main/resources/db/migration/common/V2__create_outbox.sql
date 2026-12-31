-- 보낼 이벤트를 업무와 같은 트랜잭션에 적어 둔다.
CREATE TABLE outbox (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    event_id     VARCHAR(64)  NOT NULL,
    topic        VARCHAR(100) NOT NULL,
    event_key    VARCHAR(200) NOT NULL,
    message      JSON         NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'PENDING', -- PENDING, SENT
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    sent_at      DATETIME(6)  NULL,
    CONSTRAINT uk_outbox_event UNIQUE (event_id),
    INDEX idx_outbox_pending (status, id)
);
