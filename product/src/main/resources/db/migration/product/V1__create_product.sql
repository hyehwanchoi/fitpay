CREATE TABLE product (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    isbn            VARCHAR(20)  NOT NULL,
    title           VARCHAR(200) NOT NULL,
    author          VARCHAR(100) NOT NULL,
    level           INT          NOT NULL,
    rental_fee      BIGINT       NOT NULL,
    deposit         BIGINT       NOT NULL,
    available_count INT          NOT NULL,
    status          VARCHAR(30)  NOT NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_product_isbn UNIQUE (isbn),
    CONSTRAINT ck_product_available CHECK (available_count >= 0),
    INDEX idx_product_level (level, status, id)
);
