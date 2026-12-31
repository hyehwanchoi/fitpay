-- 관리자가 손으로 한 일. 더하기만 하고 고치거나 지우지 않는다.
CREATE TABLE admin_audit_log (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    admin_id    BIGINT       NOT NULL,
    action      VARCHAR(50)  NOT NULL,
    target      VARCHAR(200) NOT NULL,
    reason      VARCHAR(200) NOT NULL,
    before_json JSON         NULL,
    after_json  JSON         NULL,
    trace_id    VARCHAR(64)  NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_audit_target (target, id)
);
