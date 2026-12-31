CREATE TABLE orders (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_no   VARCHAR(40) NOT NULL,
    member_id  BIGINT      NOT NULL,
    status     VARCHAR(30) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_orders_order_no UNIQUE (order_no),
    INDEX idx_orders_member (member_id, id),
    INDEX idx_orders_expire (status, expires_at)
);

CREATE TABLE order_line (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id    BIGINT       NOT NULL,
    product_id  BIGINT       NOT NULL,
    title       VARCHAR(200) NOT NULL,
    rental_fee  BIGINT       NOT NULL,
    deposit     BIGINT       NOT NULL,
    status      VARCHAR(30)  NOT NULL,
    due_date    DATE         NULL,
    tracking_no VARCHAR(40)  NULL,
    CONSTRAINT uk_order_line_tracking UNIQUE (tracking_no),
    CONSTRAINT fk_order_line_order FOREIGN KEY (order_id) REFERENCES orders (id),
    INDEX idx_order_line_due (status, due_date, id)
);

-- 상태가 바뀐 이력. 더하기만 하고 고치거나 지우지 않는다.
CREATE TABLE order_status_history (
    id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id    BIGINT      NOT NULL,
    line_id     BIGINT      NULL,
    from_status VARCHAR(30) NOT NULL,
    to_status   VARCHAR(30) NOT NULL,
    reason      VARCHAR(50) NOT NULL,
    trace_id    VARCHAR(64) NULL,
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_order_history (order_id, id)
);
