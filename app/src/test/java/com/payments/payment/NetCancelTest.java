package com.payments.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.order.domain.Order;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.payment.application.OrderPort;
import com.payments.payment.application.PaymentService;
import com.payments.payment.domain.PaymentStatus;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.FakePg;
import com.payments.support.LogCapture;
import com.payments.support.TestData;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class NetCancelTest extends AbstractIntegrationTest {

    @Autowired ApprovePaymentService approve;
    @Autowired PaymentService payments;
    @Autowired OrderService orders;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;
    @MockitoSpyBean OrderPort orderPort;

    long member;
    String key = "pk-" + UUID.randomUUID();

    void payWhileDbFails() {
        member = data.member();
        Order order = orders.create(member, List.of(data.book(1)));
        doThrow(new IllegalStateException("DB 오류")).when(orderPort).markPaid(any());

        assertThatThrownBy(
                        () ->
                                approve.approve(
                                        new ApprovePaymentService.Command(
                                                member, key, order.orderNo(), Money.of(2000))))
                .hasMessage("DB 오류");
    }

    @Test
    void 저장에_실패하면_바로_PG를_취소한다() {
        payWhileDbFails();

        assertThat(FakePg.count("cancel", key)).isEqualTo(1);
        assertThat(payments.get(member, key).status()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void 취소도_실패하면_사람을_부른다() {
        FakePg.reply("cancel", 403, "{\"code\": \"NOT_CANCELABLE_PAYMENT\"}");

        try (var logs = new LogCapture()) {
            payWhileDbFails();

            assertThat(logs.events("payment.net_cancel_failed")).hasSize(1);
        }
        assertThat(
                        jdbc.sql(
                                        "SELECT COUNT(*) FROM payment_db.payment_recovery WHERE"
                                                + " payment_key = ?")
                                .param(key)
                                .query(Integer.class)
                                .single())
                .isEqualTo(1);
    }
}
