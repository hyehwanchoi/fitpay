package com.payments.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ProductServiceTest extends AbstractIntegrationTest {

    @Autowired ProductService service;

    @Test
    void 열_명이_동시에_입고해도_모두_더해진다() throws Exception {
        Product book = service.register(BookFixture.book());

        Concurrent.run(10, i -> service.stockIn(book.id(), 1));

        assertThat(service.get(book.id()).availableCount()).isEqualTo(10);
    }

    @Test
    void 남은_책이_없으면_잡을_수_없다() {
        Product book = service.register(BookFixture.book());
        service.stockIn(book.id(), 1);
        service.reserve(book.id());

        assertThatThrownBy(() -> service.reserve(book.id()))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PRODUCT_OUT_OF_STOCK);
        assertThat(service.get(book.id()).availableCount()).isZero();
    }

    @Test
    void 대여_중지한_책은_남아_있어도_잡을_수_없다() {
        Product book = service.register(BookFixture.book());
        service.stockIn(book.id(), 1);
        service.stopRental(book.id());

        assertThatThrownBy(() -> service.reserve(book.id()))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PRODUCT_NOT_ON_RENTAL);
    }
}
