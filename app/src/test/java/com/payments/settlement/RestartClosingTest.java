package com.payments.settlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;

import com.payments.common.Money;
import com.payments.settlement.application.ClosingRepository;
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
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class RestartClosingTest extends AbstractIntegrationTest {

    @Autowired BatchRunner batch;
    @Autowired RevenueService revenue;
    @MockitoSpyBean ClosingRepository closing;

    LocalDate date =
            LocalDate.of(2100, 1, 1).plusDays(ThreadLocalRandom.current().nextInt(100_000));

    // 2,500건이면 천 건, 천 건, 오백 건으로 세 번에 나눠 처리한다.
    @BeforeEach
    void sold() {
        Instant noon = date.atTime(12, 0).atZone(ZoneId.of("Asia/Seoul")).toInstant();
        revenue.record(
                IntStream.range(0, 2500)
                        .mapToObj(
                                i ->
                                        new RevenueTransaction(
                                                "R-" + date,
                                                i,
                                                i % 2 == 0
                                                        ? RevenueType.RENTAL_FEE
                                                        : RevenueType.LATE_FEE,
                                                Money.of(100),
                                                noon))
                        .toList());
    }

    void failOnSecondChunk(RuntimeException e) {
        doCallRealMethod().doThrow(e).doCallRealMethod().when(closing).add(any(), any());
    }

    List<Long> amounts() {
        return closing.find(date).stream().map(DailyRevenue::amount).filter(a -> a > 0).toList();
    }

    @Test
    void 죽은_곳부터_이어서_하면_한_번에_한_것과_같다() {
        failOnSecondChunk(new IllegalStateException("서버가 꺼졌다"));

        assertThat(batch.run("dailyClosingJob", date).getStatus()).isEqualTo(BatchStatus.FAILED);
        assertThat(amounts()).containsExactly(50_000L, 50_000L);

        JobExecution again = batch.run("dailyClosingJob", date);

        assertThat(again.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(amounts()).containsExactly(125_000L, 125_000L);
        assertThat(again.getStepExecutions())
                .filteredOn(s -> s.getStepName().equals("sumRevenue"))
                .first()
                .extracting(StepExecution::getReadCount)
                .isEqualTo(1500L);
    }

    @Test
    void 잠깐_잠긴_것은_다시_해_본다() {
        failOnSecondChunk(new CannotAcquireLockException("데드락"));

        assertThat(batch.run("dailyClosingJob", date).getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(amounts()).containsExactly(125_000L, 125_000L);
    }
}
