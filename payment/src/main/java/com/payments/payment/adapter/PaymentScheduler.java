package com.payments.payment.adapter;

import com.payments.common.LogContext;
import com.payments.payment.application.RecoverPaymentService;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class PaymentScheduler {

    private static final Duration WAIT = Duration.ofMinutes(1);

    private final RecoverPaymentService recover;
    private final Clock clock;

    PaymentScheduler(RecoverPaymentService recover, Clock clock) {
        this.recover = recover;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "30s")
    void recover() {
        try (var ignored = LogContext.with("traceId", "job-" + UUID.randomUUID())) {
            recover.recover(clock.instant().minus(WAIT));
        }
    }
}
