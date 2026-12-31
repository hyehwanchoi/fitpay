package com.payments.settlement.domain;

/** 부가세가 포함된 금액을 공급가액과 부가세로 나눈다. 1원 미만은 반올림한다. */
public final class RevenueCalculator {

    public record Split(long supply, long vat) {}

    public static Split split(long total) {
        long sign = total < 0 ? -1 : 1;
        long abs = Math.abs(total);
        long vat = sign * ((abs * 2 + 11) / 22);
        return new Split(total - vat, vat);
    }

    private RevenueCalculator() {}
}
