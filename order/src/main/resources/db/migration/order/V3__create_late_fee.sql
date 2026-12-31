-- 연체료 장부. 붙으면 더하기, 깎아 주면 빼기로 적는다. 고치거나 지우지 않는다.
CREATE TABLE late_fee (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_line_id BIGINT       NOT NULL,
    source        VARCHAR(60)  NOT NULL, -- DAY-2026-03-02 또는 WAIVE-번호
    amount        BIGINT       NOT NULL,
    reason        VARCHAR(200) NULL,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_late_fee UNIQUE (order_line_id, source)
);
