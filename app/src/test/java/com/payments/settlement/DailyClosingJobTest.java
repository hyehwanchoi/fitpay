package com.payments.settlement;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.Money;
import com.payments.settlement.application.ClosingRepository;
import com.payments.settlement.application.RevenueService;
import com.payments.settlement.domain.DailyRevenue;
import com.payments.settlement.domain.RevenueTransaction;
import com.payments.settlement.domain.RevenueType;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.BatchRunner;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.beans.factory.annotation.Autowired;

class DailyClosingJobTest extends AbstractIntegrationTest {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Autowired BatchRunner batch;
    @Autowired RevenueService revenue;
    @Autowired ClosingRepository closing;

    // 다른 테스트와 겹치지 않게 먼 미래의 아무 날이나 고른다.
    LocalDate date =
            LocalDate.of(2100, 1, 1).plusDays(ThreadLocalRandom.current().nextInt(100_000));

    void sold(RevenueType type, long amount, LocalDateTime at) {
        revenue.record(
                List.of(
                        new RevenueTransaction(
                                "T-" + UUID.randomUUID(),
                                1L,
                                type,
                                Money.of(amount),
                                at.atZone(SEOUL).toInstant())));
    }

    DailyRevenue result(RevenueType type) {
        return closing.find(date).stream().filter(r -> r.type() == type).findFirst().orElseThrow();
    }

    @Test
    void 종류별로_더하고_부가세를_나눈다() {
        sold(RevenueType.RENTAL_FEE, 2000, date.atTime(10, 0));
        sold(RevenueType.RENTAL_FEE, 9000, date.atTime(11, 0));
        sold(RevenueType.RENTAL_CANCEL, 2000, date.atTime(12, 0));

        assertThat(batch.run("dailyClosingJob", date).getStatus()).isEqualTo(BatchStatus.COMPLETED);

        assertThat(result(RevenueType.RENTAL_FEE))
                .isEqualTo(
                        new DailyRevenue(
                                date, RevenueType.RENTAL_FEE, 2, 11000, 10000, 1000, "DRAFT"));
        assertThat(result(RevenueType.RENTAL_CANCEL).amount()).isEqualTo(-2000);
        assertThat(result(RevenueType.LATE_FEE).txCount()).isZero();
    }

    @Test
    void 자정_앞뒤가_정확히_갈린다() {
        sold(RevenueType.LATE_FEE, 1, date.atStartOfDay().minusNanos(1000));
        sold(RevenueType.LATE_FEE, 10, date.atStartOfDay());
        sold(RevenueType.LATE_FEE, 100, date.plusDays(1).atStartOfDay().minusNanos(1000));
        sold(RevenueType.LATE_FEE, 1000, date.plusDays(1).atStartOfDay());

        batch.run("dailyClosingJob", date);

        assertThat(result(RevenueType.LATE_FEE).amount()).isEqualTo(110);
    }
}
