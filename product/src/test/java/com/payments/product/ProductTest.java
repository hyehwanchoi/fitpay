package com.payments.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.BusinessException;
import com.payments.common.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProductTest {

    Product book =
            Product.register(
                    "9780064440202",
                    "Frog and Toad",
                    "Arnold Lobel",
                    2,
                    Money.of(2000),
                    Money.of(10000));

    @Test
    void 처음에는_빌릴_수_있는_권수가_0이다() {
        assertThat(book.availableCount()).isZero();
    }

    @Test
    void 입고하면_권수가_늘어난다() {
        book.stockIn(3);

        assertThat(book.availableCount()).isEqualTo(3);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void 입고는_한_권_이상이어야_한다(int count) {
        assertThatThrownBy(() -> book.stockIn(count)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 대여를_중지하면_빌릴_수_없다() {
        book.stockIn(1);
        book.stopRental();

        assertThatThrownBy(book::requireOnRental).isInstanceOf(BusinessException.class);
    }
}
