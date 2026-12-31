package com.payments.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyTest {
    @Test
    void 음수로는_만들_수_없다() {
        // given
        long negativeAmount = -1;

        // when & then
        assertThatThrownBy(() -> Money.of(negativeAmount))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("음수");
    }

    @Test
    void 금액을_더한다() {
        Money result = Money.of(1000).plus(Money.of(500));

        assertThat(result).isEqualTo(Money.of(1500));
    }

    @Test
    void 금액을_뺀다() {
        Money result = Money.of(1000).minus(Money.of(300));

        assertThat(result).isEqualTo(Money.of(700));
    }

    @Test
    void 가진_금액보다_많이_뺄_수_없다() {
        assertThatThrownBy(() -> Money.of(1000).minus(Money.of(1500)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 너무_큰_금액은_더할_수_없다() {
        Money max = Money.of(Long.MAX_VALUE);

        assertThatThrownBy(() -> max.plus(Money.of(1))).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void 금액에_수량을_곱한다() {
        Money result = Money.of(3000).multiply(3);

        assertThat(result).isEqualTo(Money.of(9000));
    }

    @Test
    void 곱한_금액이_너무_크면_예외가_난다() {
        Money max = Money.of(Long.MAX_VALUE);

        assertThatThrownBy(() -> max.multiply(3)).isInstanceOf(ArithmeticException.class);
    }

    @ParameterizedTest
    @CsvSource({"1001, 1000, true", "1000, 1000, true", "999, 1000, false"})
    void 잔액이_결제금액_이상인지_비교한다(long balance, long price, boolean expected) {
        boolean result = Money.of(balance).isGreaterThanOrEqual(Money.of(price));

        assertThat(result).isEqualTo(expected);
    }

    @Test
    void zero는_0원이다() {
        assertThat(Money.zero()).isEqualTo(Money.of(0));
    }
}
