package com.payments.payment.adapter;

import com.payments.common.Money;
import com.payments.payment.domain.MismatchType;
import com.payments.payment.domain.PgReconciler;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import javax.sql.DataSource;
import org.springframework.batch.core.configuration.annotation.JobScope;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.listener.JobExecutionListener;
import org.springframework.batch.core.listener.SkipListener;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.database.JdbcCursorItemReader;
import org.springframework.batch.infrastructure.item.database.builder.JdbcCursorItemReaderBuilder;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.batch.infrastructure.item.file.FlatFileParseException;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

/** PG 거래 파일을 읽어 담고, 우리 결제와 비교해 어긋난 것만 남긴다. */
@Configuration
public class PgReconciliationJobConfig {

    private static final String JOB = "pgReconciliationJob";

    private final JobRepository repository;
    private final PlatformTransactionManager tx;
    private final JdbcClient jdbc;

    PgReconciliationJobConfig(
            JobRepository repository, PlatformTransactionManager tx, JdbcClient jdbc) {
        this.repository = repository;
        this.tx = tx;
        this.jdbc = jdbc;
    }

    @Bean
    Job pgReconciliationJob(Step loadPgFile, Step comparePayments, JobExecutionListener listener) {
        return new JobBuilder(JOB, repository)
                .listener(listener)
                .start(loadPgFile)
                .next(comparePayments)
                .build();
    }

    @Bean
    @JobScope
    Step loadPgFile(
            @Value("#{jobParameters['targetDate']}") LocalDate date,
            FlatFileItemReader<PgReconciler.Row> pgFileReader) {
        return new StepBuilder("loadPgFile", repository)
                .<PgReconciler.Row, PgReconciler.Row>chunk(1000)
                .transactionManager(tx)
                .reader(pgFileReader)
                .writer(rows -> rows.forEach(r -> savePgRow(date, r)))
                .faultTolerant()
                .skip(FlatFileParseException.class)
                .skipLimit(100)
                .skipListener(
                        new SkipListener<>() {
                            @Override
                            public void onSkipInRead(Throwable t) {
                                saveSkip((FlatFileParseException) t);
                            }
                        })
                .build();
    }

    @Bean
    @StepScope
    FlatFileItemReader<PgReconciler.Row> pgFileReader(
            @Value("#{jobParameters['file']}") String file) {
        return new FlatFileItemReaderBuilder<PgReconciler.Row>()
                .name("pgFileReader")
                .resource(new FileSystemResource(file))
                .linesToSkip(1)
                .delimited()
                .names("paymentKey", "amount", "status")
                .fieldSetMapper(
                        f ->
                                new PgReconciler.Row(
                                        f.readString("paymentKey"),
                                        Money.of(f.readLong("amount")),
                                        f.readString("status")))
                .build();
    }

    @Bean
    @JobScope
    Step comparePayments(
            @Value("#{jobParameters['targetDate']}") LocalDate date,
            JdbcCursorItemReader<Pair> pairReader) {
        return new StepBuilder("comparePayments", repository)
                .<Pair, Mismatch>chunk(1000)
                .transactionManager(tx)
                .reader(pairReader)
                .processor(
                        p ->
                                PgReconciler.compare(p.ours(), p.pg())
                                        .map(type -> new Mismatch(p, type))
                                        .orElse(null))
                .writer(found -> found.forEach(m -> saveMismatch(date, m)))
                .build();
    }

    // 우리에게만 있거나 PG에만 있는 것도 나오도록 양쪽 번호를 합친 다음 붙인다.
    @Bean
    @StepScope
    JdbcCursorItemReader<Pair> pairReader(
            DataSource db, @Value("#{jobParameters['targetDate']}") LocalDate date) {
        return new JdbcCursorItemReaderBuilder<Pair>()
                .name("pairReader")
                .dataSource(db)
                .sql(
                        """
                        SELECT k.payment_key, p.amount AS our_amount, p.status AS our_status, g.amount AS pg_amount, g.status AS pg_status
                        FROM (SELECT payment_key FROM payment_db.payment
                              WHERE created_at >= ? AND created_at < ? AND amount > 0 AND status IN ('DONE', 'PARTIAL_CANCELED', 'CANCELED')
                              UNION
                              SELECT payment_key FROM payment_db.pg_transaction WHERE target_date = ?) k
                        LEFT JOIN payment_db.payment p ON p.payment_key = k.payment_key
                        LEFT JOIN payment_db.pg_transaction g ON g.payment_key = k.payment_key AND g.target_date = ?
                        ORDER BY k.payment_key
                        """)
                .queryArguments(date.atStartOfDay(), date.plusDays(1).atStartOfDay(), date, date)
                .rowMapper(
                        (rs, i) ->
                                new Pair(
                                        rs.getString("payment_key"), row(rs, "our"), row(rs, "pg")))
                .build();
    }

    private static PgReconciler.Row row(ResultSet rs, String side) throws SQLException {
        String status = rs.getString(side + "_status");
        return status == null
                ? null
                : new PgReconciler.Row(
                        rs.getString("payment_key"),
                        Money.of(rs.getLong(side + "_amount")),
                        status);
    }

    private void savePgRow(LocalDate date, PgReconciler.Row r) {
        jdbc.sql(
                        """
                        REPLACE INTO payment_db.pg_transaction (target_date, payment_key, amount, status)
                        VALUES (?, ?, ?, ?)
                        """)
                .params(date, r.paymentKey(), r.amount().amount(), r.status())
                .update();
    }

    private void saveSkip(FlatFileParseException e) {
        jdbc.sql(
                        """
                        INSERT INTO payment_db.batch_skip_log (job_name, content, reason)
                        VALUES (?, ?, ?)
                        """)
                .params(JOB, e.getInput(), e.getLineNumber() + "번째 줄을 읽지 못함")
                .update();
    }

    private void saveMismatch(LocalDate date, Mismatch m) {
        jdbc.sql(
                        """
                        INSERT IGNORE INTO payment_db.reconciliation_result (target_date, payment_key, type, ours, pg)
                        VALUES (?, ?, ?, ?, ?)
                        """)
                .params(
                        Arrays.asList(
                                date,
                                m.pair().paymentKey(),
                                m.type().name(),
                                text(m.pair().ours()),
                                text(m.pair().pg())))
                .update();
    }

    private static String text(PgReconciler.Row row) {
        return row == null ? null : row.amount().amount() + " " + row.status();
    }

    record Pair(String paymentKey, PgReconciler.Row ours, PgReconciler.Row pg) {}

    record Mismatch(Pair pair, MismatchType type) {}
}
