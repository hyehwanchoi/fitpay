CREATE TABLE idempotency_record (
    id           BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id    BIGINT      NOT NULL,
    idem_key     VARCHAR(80) NOT NULL,
    request_hash CHAR(64)    NOT NULL,
    status       VARCHAR(20) NOT NULL, -- IN_PROGRESS, COMPLETED
    response     JSON        NULL,
    error_code   VARCHAR(50) NULL,
    created_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_idem_member_key UNIQUE (member_id, idem_key),
    INDEX idx_idem_created (created_at)
);
