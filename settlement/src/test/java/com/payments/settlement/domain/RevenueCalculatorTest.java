package com.payments.settlement.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RevenueCalculatorTest {

    @ParameterizedTest
    @CsvSource({
        "11000, 10000, 1000",
        "2000, 1818, 182",
        "300, 273, 27",
        "1, 1, 0",
        "0, 0, 0",
        "-2000, -1818, -182"
    })
    void 공급가액과_부가세를_더하면_원래_금액이다(long total, long supply, long vat) {
        assertThat(RevenueCalculator.split(total))
                .isEqualTo(new RevenueCalculator.Split(supply, vat));
        assertThat(supply + vat).isEqualTo(total);
    }
}
