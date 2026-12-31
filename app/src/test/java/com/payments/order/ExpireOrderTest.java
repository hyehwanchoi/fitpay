package com.payments.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
import com.payments.order.application.OrderService;
import com.payments.order.domain.OrderStatus;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import com.payments.support.TestData;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class ExpireOrderTest extends AbstractIntegrationTest {

    @Autowired OrderService orders;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;

    long member;
    long book;
    String orderNo;

    @BeforeEach
    void order() {
        member = data.member();
        book = data.book(1);
        orderNo = orders.create(member, List.of(book)).orderNo();
    }

    void tenMinutesLater() {
        jdbc.sql("UPDATE order_db.orders SET expires_at = '2020-01-01' WHERE order_no = ?")
                .param(orderNo)
                .update();
    }

    @Test
    void 시간이_지나면_책을_돌려놓는다() {
        orders.expireOverdue();
        assertThat(data.available(book)).isZero();

        tenMinutesLater();
        orders.expireOverdue();

        assertThat(data.available(book)).isEqualTo(1);
        assertThat(orders.get(member, orderNo).status()).isEqualTo(OrderStatus.EXPIRED);
    }

    @Test
    void 시간이_지난_신청은_결제할_수_없다() {
        tenMinutesLater();

        assertThatThrownBy(() -> orders.startPayment(member, orderNo))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ORDER_EXPIRED);
    }

    @Test
    void 만료와_취소가_겹쳐도_책은_한_권만_돌아온다() throws Exception {
        tenMinutesLater();

        Concurrent.run(
                2,
                i -> {
                    if (i == 0) {
                        orders.expireOverdue();
                    } else {
                        orders.cancel(member, orderNo);
                    }
                });

        assertThat(data.available(book)).isEqualTo(1);
    }

    @Test
    void 결제_중인_신청은_만료하지_않는다() {
        orders.startPayment(member, orderNo);
        tenMinutesLater();
        orders.expireOverdue();

        assertThat(orders.get(member, orderNo).status()).isEqualTo(OrderStatus.PAYMENT_PENDING);
    }
}
