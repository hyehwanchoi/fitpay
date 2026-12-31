package com.payments.order.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class OrderStatusTest {

    static final Set<String> ALLOWED =
            Set.of(
                    "CREATED>PAYMENT_PENDING",
                    "CREATED>CANCELED",
                    "CREATED>EXPIRED",
                    "PAYMENT_PENDING>PAID",
                    "PAYMENT_PENDING>PAYMENT_FAILED",
                    "PAYMENT_FAILED>PAYMENT_PENDING",
                    "PAYMENT_FAILED>CANCELED",
                    "PAYMENT_FAILED>EXPIRED",
                    "PAID>CANCELED");

    @Test
    void 표에_있는_이동만_된다() {
        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : OrderStatus.values()) {
                assertThat(from.canGoTo(to))
                        .as(from + ">" + to)
                        .isEqualTo(ALLOWED.contains(from + ">" + to));
            }
        }
    }
}
