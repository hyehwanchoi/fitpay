package com.payments.payment;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.order.domain.Order;
import com.payments.order.domain.OrderStatus;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.payment.application.CancelPaymentService;
import com.payments.payment.application.PaymentService;
import com.payments.payment.application.RecoverPaymentService;
import com.payments.payment.domain.PaymentStatus;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.FakePg;
import com.payments.support.TestData;
import com.payments.wallet.application.WalletService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RecoverPaymentTest extends AbstractIntegrationTest {

    @Autowired RecoverPaymentService recover;
    @Autowired ApprovePaymentService approve;
    @Autowired CancelPaymentService cancel;
    @Autowired PaymentService payments;
    @Autowired OrderService orders;
    @Autowired WalletService wallets;
    @Autowired TestData data;

    long member;
    Order order;
    String key = "pk-" + UUID.randomUUID();

    @BeforeEach
    void order() {
        member = data.member();
        order = orders.create(member, List.of(data.book(1)));
    }

    void pay() {
        approve.approve(
                new ApprovePaymentService.Command(
                        member, key, order.orderNo(), Money.of(1500), Money.of(500)));
    }

    void recoverNow() {
        FakePg.reset();
        recover.recover(Instant.now().plusSeconds(60));
    }

    @Test
    void PG가_승인했다고_하면_완료로_확정한다() {
        FakePg.slow("confirm");
        pay();
        FakePg.reset();
        FakePg.reply(key, 200, "{\"status\": \"DONE\"}");

        recover.recover(Instant.now().plusSeconds(60));

        assertThat(payments.get(member, key).status()).isEqualTo(PaymentStatus.DONE);
        assertThat(orders.get(member, order.orderNo()).status()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void PG에_없는_결제면_실패로_확정하고_핏머니를_돌려준다() {
        FakePg.reply("confirm", 500, "{}");
        pay();
        FakePg.reset();
        FakePg.reply(key, 404, "{\"code\": \"NOT_FOUND_PAYMENT\"}");

        recover.recover(Instant.now().plusSeconds(60));

        assertThat(payments.get(member, key).status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(wallets.get(member).balance()).isEqualTo(Money.of(100_000));
    }

    @Test
    void 방금_일어난_일은_건드리지_않는다() {
        FakePg.reply("confirm", 500, "{}");
        pay();

        recover.recover(Instant.now().minusSeconds(3600 * 24));

        assertThat(payments.get(member, key).status()).isEqualTo(PaymentStatus.UNKNOWN);
    }

    @Test
    void 답을_못_받은_취소는_같은_키로_다시_보낸다() {
        pay();
        FakePg.reply("cancel", 500, "{}");
        cancel.cancelAll(member, key, "단순 변심");
        assertThat(payments.get(member, key).status()).isEqualTo(PaymentStatus.DONE);

        recoverNow();

        assertThat(payments.get(member, key).status()).isEqualTo(PaymentStatus.CANCELED);
    }
}
