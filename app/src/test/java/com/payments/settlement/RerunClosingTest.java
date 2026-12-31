package com.payments.settlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.beans.factory.annotation.Autowired;

class RerunClosingTest extends AbstractIntegrationTest {

    @Autowired BatchRunner batch;
    @Autowired RevenueService revenue;
    @Autowired ClosingService closing;

    LocalDate date =
            LocalDate.of(2100, 1, 1).plusDays(ThreadLocalRandom.current().nextInt(100_000));

    void sold(long amount) {
        Instant noon = date.atTime(12, 0).atZone(ZoneId.of("Asia/Seoul")).toInstant();
        revenue.record(
                List.of(
                        new RevenueTransaction(
                                "T-" + UUID.randomUUID(),
                                1L,
                                RevenueType.RENTAL_FEE,
                                Money.of(amount),
                                noon)));
    }

    BatchStatus close(String runId) {
        return batch.run("dailyClosingJob", date, Map.of("runId", runId)).getStatus();
    }

    long total() {
        return closing.find(date).stream().mapToLong(DailyRevenue::amount).sum();
    }

    @BeforeEach
    void closed() {
        sold(2000);
        close("1");
    }

    @Test
    void 같은_조건으로_두_번_돌리면_거절된다() {
        assertThatThrownBy(() -> close("1"))
                .hasCauseInstanceOf(JobInstanceAlreadyCompleteException.class);
    }

    @Test
    void 번호를_바꿔_다시_마감하면_처음부터_다시_센다() {
        sold(3000);

        assertThat(close("2")).isEqualTo(BatchStatus.COMPLETED);

        assertThat(total()).isEqualTo(5000);
        assertThat(closing.find(date)).hasSize(RevenueType.values().length);
    }

    @Test
    void 확정한_날짜는_다시_마감할_수_없다() {
        closing.confirm(date);

        assertThat(close("2")).isEqualTo(BatchStatus.FAILED);
        assertThat(total()).isEqualTo(2000);
    }

    @Test
    void 마감_뒤에_들어온_거래가_있으면_확정을_막는다() {
        sold(3000);

        assertThatThrownBy(() -> closing.confirm(date))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CLOSING_NOT_MATCHED);
    }
}
