package com.payments.payment.adapter;

import com.payments.common.Money;
import com.payments.payment.application.PgPort;
import com.payments.payment.application.PgResult;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/** PG가 계속 답하지 않으면 잠깐 부르지 않는다. */
@Primary
@Component
@ConditionalOnProperty(name = "pg.circuit-enabled", matchIfMissing = true)
public class PgCircuitBreaker implements PgPort {

    private static final Logger log = LoggerFactory.getLogger(PgCircuitBreaker.class);

    private final PgPort pg;
    private final CircuitBreaker breaker;

    // 최근 20번 가운데 절반 넘게 모름이면 끊는다. 10번이 쌓이기 전에는 판단하지 않는다.
    public PgCircuitBreaker(
            @Qualifier("tossPgAdapter") PgPort pg, @Value("${pg.circuit-wait:30s}") Duration wait) {
        this.pg = pg;
        this.breaker =
                CircuitBreaker.of(
                        "pg",
                        CircuitBreakerConfig.custom()
                                .slidingWindowSize(20)
                                .minimumNumberOfCalls(10)
                                .failureRateThreshold(50)
                                .waitDurationInOpenState(wait)
                                .permittedNumberOfCallsInHalfOpenState(3)
                                .build());
        breaker.getEventPublisher()
                .onStateTransition(
                        e ->
                                log.atWarn()
                                        .addKeyValue("event.action", "pg.circuit")
                                        .addKeyValue("state", e.getStateTransition())
                                        .log("pg.circuit"));
    }

    @Override
    public PgResult approve(String paymentKey, String orderNo, Money amount) {
        return call(
                () -> pg.approve(paymentKey, orderNo, amount),
                PgResult.rejected("PG_CIRCUIT_OPEN"));
    }

    @Override
    public PgResult cancel(String paymentKey, String cancelKey, Money amount, String reason) {
        return call(
                () -> pg.cancel(paymentKey, cancelKey, amount, reason),
                PgResult.unknown("PG_CIRCUIT_OPEN"));
    }

    @Override
    public PgResult find(String paymentKey) {
        return call(() -> pg.find(paymentKey), PgResult.unknown("PG_CIRCUIT_OPEN"));
    }

    private PgResult call(Supplier<PgResult> work, PgResult whenOpen) {
        if (!breaker.tryAcquirePermission()) {
            return whenOpen;
        }
        long start = System.nanoTime();
        PgResult result = work.get();
        long took = System.nanoTime() - start;
        if (result.outcome() == PgResult.Outcome.UNKNOWN) {
            breaker.onError(took, TimeUnit.NANOSECONDS, new IllegalStateException(result.code()));
        } else {
            breaker.onSuccess(took, TimeUnit.NANOSECONDS);
        }
        return result;
    }
}
