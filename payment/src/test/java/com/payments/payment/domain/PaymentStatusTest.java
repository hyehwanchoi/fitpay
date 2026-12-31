package com.payments.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class PaymentStatusTest {

    static final Set<String> ALLOWED =
            Set.of(
                    "READY>IN_PROGRESS",
                    "IN_PROGRESS>DONE",
                    "IN_PROGRESS>FAILED",
                    "IN_PROGRESS>UNKNOWN",
                    "UNKNOWN>DONE",
                    "UNKNOWN>FAILED",
                    "DONE>PARTIAL_CANCELED",
                    "DONE>CANCELED",
                    "PARTIAL_CANCELED>PARTIAL_CANCELED",
                    "PARTIAL_CANCELED>CANCELED");

    @Test
    void 표에_있는_이동만_된다() {
        for (PaymentStatus from : PaymentStatus.values()) {
            for (PaymentStatus to : PaymentStatus.values()) {
                assertThat(from.canGoTo(to))
                        .as(from + ">" + to)
                        .isEqualTo(ALLOWED.contains(from + ">" + to));
            }
        }
    }
}
