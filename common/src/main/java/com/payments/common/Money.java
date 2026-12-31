package com.payments.common;

public record Money(long amount) {

    public Money {
        if (amount < 0) {
            throw new IllegalArgumentException("금액은 음수일 수 없습니다: " + amount);
        }
    }

    public static Money of(long amount) {
        return new Money(amount);
    }

    public static Money zero() {
        return new Money(0);
    }

    public Money plus(Money other) {
        return new Money(Math.addExact(amount, other.amount));
    }

    public Money minus(Money other) {
        return new Money(amount - other.amount);
    }

    public Money multiply(int quantity) {
        return new Money(Math.multiplyExact(amount, quantity));
    }

    public boolean isGreaterThanOrEqual(Money other) {
        return amount >= other.amount;
    }
}
