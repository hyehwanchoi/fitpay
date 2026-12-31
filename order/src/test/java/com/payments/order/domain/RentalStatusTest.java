package com.payments.order.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class RentalStatusTest {

    static final Set<String> ALLOWED =
            Set.of(
                    "REQUESTED>PAID",
                    "REQUESTED>CANCELED",
                    "PAID>SHIPPED",
                    "PAID>CANCELED",
                    "SHIPPED>RENTED",
                    "RENTED>RETURNED",
                    "RENTED>OVERDUE",
                    "OVERDUE>RETURNED",
                    "OVERDUE>LOST",
                    "RETURNED>CLOSED",
                    "RETURNED>DAMAGED",
                    "RETURNED>LOST");

    @Test
    void 표에_있는_이동만_된다() {
        for (RentalStatus from : RentalStatus.values()) {
            for (RentalStatus to : RentalStatus.values()) {
                assertThat(from.canGoTo(to))
                        .as(from + ">" + to)
                        .isEqualTo(ALLOWED.contains(from + ">" + to));
            }
        }
    }

    @Test
    void 출고한_뒤에는_취소할_수_없다() {
        assertThat(RentalStatus.SHIPPED.canGoTo(RentalStatus.CANCELED)).isFalse();
    }
}
