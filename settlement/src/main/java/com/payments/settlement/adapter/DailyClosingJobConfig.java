package com.payments.settlement.adapter;

import com.payments.common.Money;
import com.payments.settlement.application.ClosingRepository;
import com.payments.settlement.application.ClosingService;
import com.payments.settlement.domain.DailyRevenue;
import com.payments.settlement.domain.RevenueCalculator;
import com.payments.settlement.domain.RevenueTransaction;
import com.payments.settlement.domain.RevenueType;
import java.time.LocalDate;
import java.util.List;
import java.util.LongSummaryStatistics;
import java.util.Map;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.springframework.batch.core.configuration.annotation.JobScope;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.listener.JobExecutionListener;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.database.JdbcPagingItemReader;
import org.springframework.batch.infrastructure.item.database.Order;
import org.springframework.batch.infrastructure.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.transaction.PlatformTransactionManager;

/** 하루 매출 마감. 0으로 시작하고, 천 건씩 더하고, 부가세를 나눈다. */
@Configuration
public class DailyClosingJobConfig {

    private static final int CHUNK = 1000;

    private final JobRepository repository;
    private final PlatformTransactionManager tx;
    private final ClosingRepository closing;
    private final ClosingService service;

    DailyClosingJobConfig(
            JobRepository repository,
            PlatformTransactionManager tx,
            ClosingRepository closing,
            ClosingService service) {
        this.repository = repository;
        this.tx = tx;
        this.closing = closing;
        this.service = service;
    }

    @Bean
    Job dailyClosingJob(
            Step resetClosing, Step sumRevenue, Step splitVat, JobExecutionListener listener) {
        return new JobBuilder("dailyClosingJob", repository)
                .listener(listener)
                .start(resetClosing)
                .next(sumRevenue)
                .next(splitVat)
                .build();
    }

    @Bean
    @JobScope
    Step resetClosing(@Value("#{jobParameters['targetDate']}") LocalDate date) {
        return new StepBuilder("resetClosing", repository)
                .tasklet(
                        (step, context) -> {
                            service.reset(date);
                            return RepeatStatus.FINISHED;
                        },
                        tx)
                .build();
    }

    @Bean
    @JobScope
    Step sumRevenue(
            @Value("#{jobParameters['targetDate']}") LocalDate date,
            JdbcPagingItemReader<RevenueTransaction> revenueReader) {
        return new StepBuilder("sumRevenue", repository)
                .<RevenueTransaction, RevenueTransaction>chunk(CHUNK)
                .transactionManager(tx)
                .reader(revenueReader)
                .writer(items -> addUp(date, items.getItems()))
                .faultTolerant()
                .retry(TransientDataAccessException.class)
                .retryLimit(3)
                .build();
    }

    // 천 건을 메모리에서 종류별로 더한 다음, 종류마다 UPDATE 한 번씩만 한다.
    private void addUp(LocalDate date, List<? extends RevenueTransaction> items) {
        Map<RevenueType, LongSummaryStatistics> sums =
                items.stream()
                        .collect(
                                Collectors.groupingBy(
                                        RevenueTransaction::type,
                                        Collectors.summarizingLong(
                                                t -> t.type().sign() * t.amount().amount())));
        closing.add(
                date,
                sums.entrySet().stream()
                        .map(
                                e ->
                                        new ClosingRepository.Sum(
                                                e.getKey(),
                                                e.getValue().getCount(),
                                                e.getValue().getSum()))
                        .toList());
    }

    @Bean
    @JobScope
    Step splitVat(@Value("#{jobParameters['targetDate']}") LocalDate date) {
        return new StepBuilder("splitVat", repository)
                .tasklet(
                        (step, context) -> {
                            for (DailyRevenue r : closing.find(date)) {
                                var split = RevenueCalculator.split(r.amount());
                                closing.saveVat(
                                        new DailyRevenue(
                                                date,
                                                r.type(),
                                                r.txCount(),
                                                r.amount(),
                                                split.supply(),
                                                split.vat(),
                                                r.status()));
                            }
                            return RepeatStatus.FINISHED;
                        },
                        tx)
                .build();
    }

    @Bean
    @StepScope
    JdbcPagingItemReader<RevenueTransaction> revenueReader(
            DataSource db, @Value("#{jobParameters['targetDate']}") LocalDate date)
            throws Exception {
        return new JdbcPagingItemReaderBuilder<RevenueTransaction>()
                .name("revenueReader")
                .dataSource(db)
                .pageSize(CHUNK)
                .selectClause("SELECT *")
                .fromClause("FROM settlement_db.revenue_transaction")
                .whereClause("WHERE closing_date = :date")
                .sortKeys(Map.of("id", Order.ASCENDING))
                .parameterValues(Map.of("date", date))
                .rowMapper(
                        (rs, row) ->
                                new RevenueTransaction(
                                        rs.getString("source_tx_id"),
                                        rs.getLong("order_line_id"),
                                        RevenueType.valueOf(rs.getString("type")),
                                        Money.of(rs.getLong("amount")),
                                        rs.getTimestamp("occurred_at").toInstant()))
                .build();
    }
}
