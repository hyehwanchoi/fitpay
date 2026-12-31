package com.payments.settlement.domain;

/** 매출 종류. sign은 매출이 늘면 1, 줄면 -1이다. 보증금을 묶고 푸는 것은 매출이 아니다. */
public enum RevenueType {
    RENTAL_FEE(1),
    RENTAL_CANCEL(-1),
    LATE_FEE(1),
    DEPOSIT_FORFEIT(1);

    private final int sign;

    RevenueType(int sign) {
        this.sign = sign;
    }

    public int sign() {
        return sign;
    }
}
