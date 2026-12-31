package com.payments.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.order.domain.Order;
import com.payments.order.domain.OrderStatus;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.payment.application.ApprovePaymentService.Command;
import com.payments.payment.domain.Payment;
import com.payments.payment.domain.PaymentStatus;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import com.payments.support.FakePg;
import com.payments.support.LogCapture;
import com.payments.support.TestData;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ApprovePaymentTest extends AbstractIntegrationTest {

    @Autowired ApprovePaymentService payments;
    @Autowired OrderService orders;
    @Autowired TestData data;

    long member;
    Order order;
    String key = "pk-" + UUID.randomUUID();

    @BeforeEach
    void setUp() {
        member = data.member();
        order = orders.create(member, List.of(data.book(3)));
    }

    Payment approve(String paymentKey, long amount) {
        return payments.approve(new Command(member, paymentKey, order.orderNo(), Money.of(amount)));
    }

    OrderStatus orderStatus() {
        return orders.get(member, order.orderNo()).status();
    }

    @Test
    void 승인되면_신청도_결제_완료가_된다() {
        assertThat(approve(key, 2000).status()).isEqualTo(PaymentStatus.DONE);
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void 금액이_다르면_PG를_부르지_않는다() {
        assertThatThrownBy(() -> approve(key, 100))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_AMOUNT_MISMATCH);

        assertThat(FakePg.count("confirm", key)).isZero();
        assertThat(orderStatus()).isEqualTo(OrderStatus.CREATED);
    }

    @Test
    void 카드가_거절되면_다른_카드로_다시_결제할_수_있다() {
        FakePg.reply("confirm", 403, "{\"code\": \"REJECT_CARD_PAYMENT\"}");
        assertThatThrownBy(() -> approve(key, 2000))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_REJECTED);
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);

        FakePg.reset();
        assertThat(approve("pk-" + UUID.randomUUID(), 2000).status()).isEqualTo(PaymentStatus.DONE);
    }

    @Test
    void 답이_없으면_모름으로_두고_신청은_결제_중에_머문다() {
        FakePg.slow("confirm");

        assertThat(approve(key, 2000).status()).isEqualTo(PaymentStatus.UNKNOWN);
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
    }

    @Test
    void 탭_두_개에서_동시에_결제해도_PG는_한_번만_불린다() throws Exception {
        String suffix = UUID.randomUUID().toString();

        var failures = Concurrent.run(5, i -> approve("pk" + i + suffix, 2000));

        assertThat(failures).hasSize(4);
        assertThat(FakePg.count("confirm", suffix)).isEqualTo(1);
    }

    @Test
    void 로그_한_줄로_무슨_일이_있었는지_알_수_있다() {
        try (var logs = new LogCapture()) {
            approve(key, 2000);

            assertThat(logs.events("payment.approved"))
                    .singleElement()
                    .satisfies(
                            e ->
                                    assertThat(e)
                                            .containsEntry("paymentKey", key)
                                            .containsEntry("orderNo", order.orderNo())
                                            .containsEntry("accent.amount", "2000"));
        }
    }
}
