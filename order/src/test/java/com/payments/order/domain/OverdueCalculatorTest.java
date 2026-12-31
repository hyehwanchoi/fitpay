package com.payments.order.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.Money;
import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OverdueCalculatorTest {

    static final LocalDate DUE = LocalDate.of(2026, 3, 1);

    @ParameterizedTest(name = "{0}일 지남, 지금까지 {1}원 → {2}원, 분실 {3}")
    @CsvSource({
        "0, 0, 0, false", // 기한 당일은 연체가 아니다
        "1, 0, 300, false",
        "2, 300, 300, false",
        "10, 9900, 100, false", // 보증금 10,000원을 넘지 않는다
        "10, 10000, 0, false",
        "30, 8700, 300, false",
        "31, 9000, 0, true" // 30일을 넘기면 분실
    })
    void 하루치를_판단한다(int days, long accrued, long fee, boolean lost) {
        var result =
                OverdueCalculator.judge(
                        DUE, DUE.plusDays(days), Money.of(accrued), Money.of(10_000));

        assertThat(result).isEqualTo(new OverdueCalculator.Result(Money.of(fee), lost));
    }
}
