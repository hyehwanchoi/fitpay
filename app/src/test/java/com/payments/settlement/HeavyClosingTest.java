package com.payments.settlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.settlement.application.ClosingRepository;
import com.payments.settlement.domain.DailyRevenue;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.BatchRunner;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@Tag("heavy")
class HeavyClosingTest extends AbstractIntegrationTest {

    static final LocalDate DATE = LocalDate.of(2099, 1, 1);

    @Autowired BatchRunner batch;
    @Autowired ClosingRepository closing;
    @Autowired JdbcClient jdbc;

    @BeforeEach
    void millionRows() {
        jdbc.sql("SET SESSION cte_max_recursion_depth = 1000").update();
        long start = System.nanoTime();
        int rows =
                jdbc.sql(
                                """
                                INSERT IGNORE INTO settlement_db.revenue_transaction (source_tx_id, order_line_id, type, amount, occurred_at, closing_date)
                                WITH RECURSIVE n AS (SELECT 0 AS i UNION ALL SELECT i + 1 FROM n WHERE i < 999)
                                SELECT CONCAT('SEED-', a.i, '-', b.i), a.i * 1000 + b.i,
                                       CASE WHEN b.i < 850 THEN 'RENTAL_FEE' WHEN b.i < 900 THEN 'RENTAL_CANCEL' WHEN b.i < 980 THEN 'LATE_FEE' ELSE 'DEPOSIT_FORFEIT' END,
                                       2000, TIMESTAMPADD(SECOND, (a.i * 1000 + b.i) MOD 80000, '2099-01-01 01:00:00'), '2099-01-01'
                                FROM n a CROSS JOIN n b
                                """)
                        .update();
        print("백만 건 넣기 " + rows + "건", start);
    }

    @Test
    void 한꺼번에_담으면_터지고_나눠_읽으면_끝난다() {
        long start = System.nanoTime();
        assertThatThrownBy(
                        () ->
                                jdbc.sql(
                                                """
                                                SELECT source_tx_id, order_line_id, type, amount
                                                FROM settlement_db.revenue_transaction
                                                WHERE source_tx_id LIKE 'SEED-%'
                                                """)
                                        .query()
                                        .listOfRows())
                .isInstanceOf(OutOfMemoryError.class);
        print("List에 모두 담기, 메모리 부족으로 실패", start);

        start = System.nanoTime();
        assertThat(batch.run("dailyClosingJob", DATE).getStatus()).isEqualTo(BatchStatus.COMPLETED);
        print("청크로 마감", start);
        assertThat(closing.find(DATE))
                .extracting(DailyRevenue::txCount)
                .containsExactly(850_000L, 50_000L, 80_000L, 20_000L);
    }

    private static void print(String what, long start) {
        System.out.printf("[측정] %s, %.1f초%n", what, (System.nanoTime() - start) / 1e9);
    }
}
