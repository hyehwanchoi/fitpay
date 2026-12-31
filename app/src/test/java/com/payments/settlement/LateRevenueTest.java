package com.payments.settlement;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.Money;
import com.payments.settlement.application.ClosingService;
import com.payments.settlement.application.RevenueService;
import com.payments.settlement.domain.DailyRevenue;
import com.payments.settlement.domain.RevenueTransaction;
import com.payments.settlement.domain.RevenueType;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.BatchRunner;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LateRevenueTest extends AbstractIntegrationTest {

    @Autowired BatchRunner batch;
    @Autowired RevenueService revenue;
    @Autowired ClosingService closing;

    LocalDate date =
            LocalDate.of(2100, 1, 1).plusDays(ThreadLocalRandom.current().nextInt(100_000));

    void record(RevenueType type, long amount) {
        Instant noon = date.atTime(12, 0).atZone(ZoneId.of("Asia/Seoul")).toInstant();
        revenue.record(
                List.of(
                        new RevenueTransaction(
                                "T-" + UUID.randomUUID(), 1L, type, Money.of(amount), noon)));
    }

    long total(LocalDate day) {
        return closing.find(day).stream().mapToLong(DailyRevenue::amount).sum();
    }

    @Test
    void 확정한_날의_취소가_늦게_오면_다음_날_마감에서_뺀다() {
        record(RevenueType.RENTAL_FEE, 5000);
        batch.run("dailyClosingJob", date);
        closing.confirm(date);

        record(RevenueType.RENTAL_CANCEL, 2000);
        batch.run("dailyClosingJob", date.plusDays(1));

        assertThat(total(date)).isEqualTo(5000);
        assertThat(total(date.plusDays(1))).isEqualTo(-2000);
    }
}
