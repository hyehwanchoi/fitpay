CREATE TABLE daily_revenue (
    id           BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    closing_date DATE        NOT NULL,
    type         VARCHAR(30) NOT NULL,
    tx_count     BIGINT      NOT NULL DEFAULT 0,
    amount       BIGINT      NOT NULL DEFAULT 0,
    supply       BIGINT      NOT NULL DEFAULT 0,
    vat          BIGINT      NOT NULL DEFAULT 0,
    status       VARCHAR(20) NOT NULL DEFAULT 'DRAFT', -- DRAFT, CONFIRMED
    CONSTRAINT uk_daily_revenue UNIQUE (closing_date, type)
);
