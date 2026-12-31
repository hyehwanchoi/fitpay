package com.payments.payment;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.support.AbstractIntegrationTest;
import com.payments.support.BatchRunner;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class PgReconciliationJobTest extends AbstractIntegrationTest {

    @Autowired BatchRunner batch;
    @Autowired JdbcClient jdbc;
    @TempDir Path dir;

    LocalDate date =
            LocalDate.of(2100, 1, 1).plusDays(ThreadLocalRandom.current().nextInt(100_000));
    String id = UUID.randomUUID().toString();

    void ours(String key, long amount, String status) {
        jdbc.sql(
                        """
                        INSERT INTO payment_db.payment (payment_key, order_no, member_id, amount, status, created_at)
                        VALUES (?, ?, 1, ?, ?, ?)
                        """)
                .params(key + id, key + id.substring(0, 30), amount, status, date.atTime(12, 0))
                .update();
    }

    BatchStatus run(String csv) throws IOException {
        Path file = Files.writeString(dir.resolve("pg.csv"), csv.replace("ID", id));
        return batch.run("pgReconciliationJob", date, Map.of("file", file.toString())).getStatus();
    }

    List<String> mismatches() {
        return jdbc.sql(
                        """
                        SELECT CONCAT(LEFT(payment_key, 1), ' ', type)
                        FROM payment_db.reconciliation_result
                        WHERE target_date = ?
                        ORDER BY 1
                        """)
                .param(date)
                .query(String.class)
                .list();
    }

    @Test
    void 네_가지_어긋남을_모두_찾는다() throws IOException {
        ours("a", 1000, "DONE");
        ours("b", 1000, "DONE");
        ours("c", 1000, "DONE");
        ours("d", 1000, "DONE");

        assertThat(
                        run(
                                """
                                paymentKey,amount,status
                                aID,1000,DONE
                                bID,900,DONE
                                cID,1000,CANCELED
                                eID,5000,DONE
                                """))
                .isEqualTo(BatchStatus.COMPLETED);

        assertThat(mismatches())
                .containsExactly("b AMOUNT", "c STATUS", "d ONLY_OURS", "e ONLY_PG");
    }

    @Test
    void 깨진_줄은_건너뛰고_남긴다() throws IOException {
        ours("a", 1000, "DONE");

        assertThat(run("paymentKey,amount,status\naID,1000,DONE\n깨진줄" + id + ",천원,DONE\n"))
                .isEqualTo(BatchStatus.COMPLETED);

        assertThat(mismatches()).isEmpty();
        assertThat(
                        jdbc.sql(
                                        "SELECT COUNT(*) FROM payment_db.batch_skip_log WHERE"
                                                + " content LIKE ?")
                                .param("%" + id + "%")
                                .query(Integer.class)
                                .single())
                .isEqualTo(1);
    }

    @Test
    void 파일이_없으면_실패한다() {
        assertThat(
                        batch.run("pgReconciliationJob", date, Map.of("file", dir + "/없는파일.csv"))
                                .getStatus())
                .isEqualTo(BatchStatus.FAILED);
    }
}
