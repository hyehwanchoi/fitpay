CREATE TABLE member (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    email         VARCHAR(100) NOT NULL,
    name          VARCHAR(30)  NOT NULL,
    reading_level INT          NOT NULL,
    status        VARCHAR(30)  NOT NULL,
    version       BIGINT       NOT NULL,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_member_email UNIQUE (email)
);
