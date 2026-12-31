package com.payments.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.support.AbstractServiceTest;
import com.payments.wallet.application.WalletService;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;

class RefundListenerTest extends AbstractServiceTest {

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired WalletService wallets;

    long member = ThreadLocalRandom.current().nextLong(1_000_000_000L);
    String key = "pk-" + UUID.randomUUID();

    @BeforeEach
    void charge() {
        wallets.charge(member, Money.of(10_000));
    }

    void sendRefund() {
        String payload =
                "{\\\"memberId\\\": %d, \\\"paymentKey\\\": \\\"%s\\\", \\\"amount\\\": {\\\"amount\\\": 3000}}"
                        .formatted(member, key);
        kafka.send(
                "wallet.refund.v1",
                key,
                "{\"eventId\": \"%s\", \"type\": \"RefundRequested\", \"payload\": \"%s\"}"
                        .formatted(UUID.randomUUID(), payload));
    }

    Money balance() {
        return wallets.get(member).balance();
    }

    @Test
    void 빠진_돈은_한_번만_돌려준다() {
        wallets.use(member, "USE-" + key, Money.of(3000));
        sendRefund();
        sendRefund();

        await().untilAsserted(() -> assertThat(balance()).isEqualTo(Money.of(10_000)));
        await().during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(balance()).isEqualTo(Money.of(10_000)));
    }

    @Test
    void 환불이_먼저_도착하면_늦게_온_사용을_막는다() {
        sendRefund();

        await().untilAsserted(
                        () ->
                                assertThatThrownBy(
                                                () ->
                                                        wallets.use(
                                                                member,
                                                                "USE-" + key,
                                                                Money.of(3000)))
                                        .extracting("errorCode")
                                        .isEqualTo(ErrorCode.WALLET_DUPLICATED_TX));
        assertThat(balance()).isEqualTo(Money.of(10_000));
    }
}
