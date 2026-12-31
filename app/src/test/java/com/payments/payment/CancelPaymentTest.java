package com.payments.payment;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.order.domain.Order;
import com.payments.order.domain.OrderStatus;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.payment.application.CancelPaymentService;
import com.payments.payment.application.PaymentService;
import com.payments.payment.domain.PaymentStatus;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import com.payments.support.FakePg;
import com.payments.support.TestData;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CancelPaymentTest extends AbstractIntegrationTest {

    @Autowired ApprovePaymentService approve;
    @Autowired CancelPaymentService cancel;
    @Autowired PaymentService payments;
    @Autowired OrderService orders;
    @Autowired TestData data;

    long member;
    long book;
    Order order;
    String key = "pk-" + UUID.randomUUID();

    @BeforeEach
    void paid() {
        member = data.member();
        book = data.book(3);
        order = orders.create(member, List.of(book));
        approve.approve(
                new ApprovePaymentService.Command(member, key, order.orderNo(), Money.of(2000)));
    }

    @Test
    void 전부_취소하면_책도_돌아온다() {
        cancel.cancelAll(member, key, "단순 변심");

        assertThat(payments.get(member, key).status()).isEqualTo(PaymentStatus.CANCELED);
        assertThat(orders.get(member, order.orderNo()).status()).isEqualTo(OrderStatus.CANCELED);
        assertThat(data.available(book)).isEqualTo(3);
    }

    @Test
    void 두_번_취소해도_PG에는_한_번만_간다() throws Exception {
        var failures = Concurrent.run(5, i -> cancel.cancelAll(member, key, "단순 변심"));

        assertThat(failures).hasSize(4);
        assertThat(FakePg.count("cancel", key)).isEqualTo(1);
        assertThat(data.available(book)).isEqualTo(3);
    }

    @Test
    void 나눠서_돌려줄_때도_원래_금액을_넘지_않는다() throws Exception {
        FakePg.reply("cancel", 200, "{\"status\": \"PARTIAL_CANCELED\"}");

        var failures = Concurrent.run(3, i -> cancel.refundPart(key, Money.of(900), "포장 훼손"));

        assertThat(failures)
                .singleElement()
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_CANCEL_EXCEEDED);
        assertThat(payments.get(member, key).canceledAmount()).isEqualTo(Money.of(1800));
    }

    @Test
    void 취소_답을_못_받으면_금액을_잡아_둔_채로_둔다() {
        FakePg.slow("cancel");

        cancel.cancelAll(member, key, "단순 변심");

        assertThat(payments.get(member, key).cancelingAmount()).isEqualTo(Money.of(2000));
    }
}
