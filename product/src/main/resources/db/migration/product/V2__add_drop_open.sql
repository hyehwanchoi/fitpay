-- 토요일 10시에 여는 인기 신간처럼 한꺼번에 몰리는 책
ALTER TABLE product ADD COLUMN drop_open TINYINT(1) NOT NULL DEFAULT 0;
