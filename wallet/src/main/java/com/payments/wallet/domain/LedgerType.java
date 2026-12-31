package com.payments.wallet.domain;

/** 원장에 남는 거래 종류. sign은 잔액이 늘면 1, 줄면 -1, 그대로면 0이다. */
public enum LedgerType {
    CHARGE(1),
    GIFT_CARD(1),
    USE(-1),
    REFUND(1),
    HOLD(0), // 보증금 묶기. 잔액은 그대로다.
    RELEASE(0), // 보증금 풀기
    FORFEIT(-1), // 보증금에서 빼기
    EXPIRE(-1), // 오래 안 써서 소멸
    BLOCKED(0), // 이 거래번호를 못 쓰게 막음
    ADJUST_UP(1), // 관리자가 더함
    ADJUST_DOWN(-1); // 관리자가 뺌

    private final int sign;

    LedgerType(int sign) {
        this.sign = sign;
    }

    public int sign() {
        return sign;
    }
}
