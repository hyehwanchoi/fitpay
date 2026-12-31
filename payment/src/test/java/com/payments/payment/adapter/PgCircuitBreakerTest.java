package com.payments.payment.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.payments.common.Money;
import com.payments.payment.application.PgPort;
import com.payments.payment.application.PgResult;
import java.time.Duration;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.Test;

class PgCircuitBreakerTest {

    PgPort toss = mock(PgPort.class);
    PgCircuitBreaker pg = new PgCircuitBreaker(toss, Duration.ofMillis(300));

    PgResult approve() {
        return pg.approve("pk-1", "O-1", Money.of(1000));
    }

    void tossReplies(PgResult result) {
        when(toss.approve(any(), any(), any())).thenReturn(result);
    }

    @Test
    void 계속_답이_없으면_부르지_않고_바로_거절한다() {
        tossReplies(PgResult.unknown("PG_TIMEOUT"));
        for (int i = 0; i < 10; i++) {
            approve();
        }

        assertThat(approve()).isEqualTo(PgResult.rejected("PG_CIRCUIT_OPEN"));
        verify(toss, times(10)).approve(any(), any(), any());
    }

    @Test
    void 카드_거절은_고장이_아니다() {
        tossReplies(PgResult.rejected("REJECT_CARD_PAYMENT"));
        for (int i = 0; i < 20; i++) {
            approve();
        }

        assertThat(approve()).isEqualTo(PgResult.rejected("REJECT_CARD_PAYMENT"));
    }

    @Test
    void 쉬었다가_다시_되면_원래대로_돌아온다() {
        tossReplies(PgResult.unknown("PG_TIMEOUT"));
        for (int i = 0; i < 10; i++) {
            approve();
        }
        tossReplies(PgResult.success("DONE"));

        LockSupport.parkNanos(Duration.ofMillis(400).toNanos());

        assertThat(approve()).isEqualTo(PgResult.success("DONE"));
    }

    @Test
    void 끊긴_동안_조회와_취소는_모름으로_답한다() {
        tossReplies(PgResult.unknown("PG_TIMEOUT"));
        for (int i = 0; i < 10; i++) {
            approve();
        }

        assertThat(pg.find("pk-1")).isEqualTo(PgResult.unknown("PG_CIRCUIT_OPEN"));
    }
}
