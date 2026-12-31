package com.payments.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.payments.common.Money;
import com.payments.order.application.OrderRepository;
import com.payments.order.domain.Order;
import com.payments.order.domain.OrderLine;
import com.payments.order.domain.OrderStatus;
import com.payments.support.AbstractServiceTest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class PaymentResultTest extends AbstractServiceTest {

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired OrderRepository orders;
    @Autowired TransactionTemplate tx;

    Order order;

    @BeforeEach
    void pending() {
        var line = OrderLine.request(7L, "Frog", Money.of(2000), Money.of(10_000));
        tx.executeWithoutResult(
                s -> {
                    order =
                            orders.insert(
                                    Order.create(
                                            "O-" + UUID.randomUUID(),
                                            1L,
                                            List.of(line),
                                            Instant.now()));
                    order.startPayment();
                    orders.saveChanges(order);
                });
    }

    void send(String type) {
        kafka.send(
                "payment.result.v1",
                order.orderNo(),
                "{\"eventId\": \"%s\", \"type\": \"%s\", \"payload\": \"{\\\"orderNo\\\": \\\"%s\\\", \\\"reason\\\": \\\"REJECT\\\"}\"}"
                        .formatted(UUID.randomUUID(), type, order.orderNo()));
    }

    OrderStatus status() {
        return orders.find(order.orderNo()).orElseThrow().status();
    }

    @Test
    void 승인_소식이_오면_결제_완료가_된다() {
        send("PaymentApproved");
        send("PaymentApproved");

        await().untilAsserted(() -> assertThat(status()).isEqualTo(OrderStatus.PAID));
    }

    @Test
    void 실패_소식이_오면_다시_결제할_수_있다() {
        send("PaymentFailed");

        await().untilAsserted(() -> assertThat(status()).isEqualTo(OrderStatus.PAYMENT_FAILED));
    }

    @Test
    void 결제를_시작한_적이_없으면_실패_소식은_무시한다() {
        send("PaymentApproved");
        send("PaymentFailed");

        await().during(Duration.ofSeconds(2))
                .atMost(Duration.ofSeconds(10))
                .until(() -> status() != OrderStatus.PAYMENT_FAILED);
    }
}
