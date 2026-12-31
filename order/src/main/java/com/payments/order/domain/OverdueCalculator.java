package com.payments.order.domain;

import com.payments.common.Money;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** 하루치 연체를 판단한다. DB도 시계도 모르고 날짜와 금액만 본다. */
public final class OverdueCalculator {

    public static final Money FEE_PER_DAY = Money.of(300);
    private static final int LOST_AFTER_DAYS = 30;

    public record Result(Money fee, boolean lost) {}

    public static Result judge(LocalDate dueDate, LocalDate today, Money accrued, Money deposit) {
        long days = ChronoUnit.DAYS.between(dueDate, today);
        if (days <= 0) {
            return new Result(Money.zero(), false);
        }
        if (days > LOST_AFTER_DAYS) {
            return new Result(Money.zero(), true);
        }
        Money room = deposit.minus(accrued); // 앞으로 더 받을 수 있는 금액
        return new Result(room.isGreaterThanOrEqual(FEE_PER_DAY) ? FEE_PER_DAY : room, false);
    }

    private OverdueCalculator() {}
}
