-- 매출이 생기거나 줄어든 일 한 줄. 책 한 권 단위로 쪼갠다.
CREATE TABLE revenue_transaction (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    source_tx_id  VARCHAR(100) NOT NULL,
    order_line_id BIGINT       NOT NULL,
    type          VARCHAR(30)  NOT NULL,
    amount        BIGINT       NOT NULL,
    occurred_at   DATETIME(6)  NOT NULL,
    closing_date  DATE         NOT NULL, -- 어느 날짜 마감에 들어가는지
    CONSTRAINT uk_revenue_source UNIQUE (source_tx_id, order_line_id, type),
    INDEX idx_revenue_closing (closing_date, id)
);
