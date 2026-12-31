-- amount는 카드로 낸 금액, wallet_amount는 핏머니로 낸 금액이다.
ALTER TABLE payment ADD COLUMN wallet_amount BIGINT NOT NULL DEFAULT 0;
