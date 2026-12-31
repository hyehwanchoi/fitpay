package com.payments.wallet.adapter;

import com.payments.wallet.application.WalletExpireService;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Map;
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
import org.springframework.transaction.PlatformTransactionManager;

/** 기간이 지난 상품권과 오래 안 쓴 핏머니를 정리한다. */
@Configuration
public class WalletExpireJobConfig {

    private static final int CHUNK = 100;

    private final JobRepository repository;
    private final PlatformTransactionManager tx;
    private final WalletExpireService service;

    WalletExpireJobConfig(
            JobRepository repository, PlatformTransactionManager tx, WalletExpireService service) {
        this.repository = repository;
        this.tx = tx;
        this.service = service;
    }

    @Bean
    Job walletExpireJob(Step expireGiftCards, Step expireWallets, JobExecutionListener listener) {
        return new JobBuilder("walletExpireJob", repository)
                .listener(listener)
                .start(expireGiftCards)
                .next(expireWallets)
                .build();
    }

    @Bean
    Step expireGiftCards() {
        return new StepBuilder("expireGiftCards", repository)
                .tasklet(
                        (step, context) -> {
                            step.incrementWriteCount(service.expireGiftCards());
                            return RepeatStatus.FINISHED;
                        },
                        tx)
                .build();
    }

    @Bean
    @JobScope
    Step expireWallets(
            @Value("#{jobParameters['targetDate']}") LocalDate date,
            JdbcPagingItemReader<Long> unusedWalletReader) {
        return new StepBuilder("expireWallets", repository)
                .<Long, Long>chunk(CHUNK)
                .transactionManager(tx)
                .reader(unusedWalletReader)
                .writer(ids -> ids.forEach(id -> service.expireWallet(id, date)))
                .build();
    }

    @Bean
    @StepScope
    JdbcPagingItemReader<Long> unusedWalletReader(
            DataSource db, @Value("#{jobParameters['targetDate']}") LocalDate date)
            throws Exception {
        return new JdbcPagingItemReaderBuilder<Long>()
                .name("unusedWalletReader")
                .dataSource(db)
                .pageSize(CHUNK)
                .selectClause("SELECT w.member_id")
                .fromClause("FROM wallet_db.wallet w")
                .whereClause(
                        """
                        WHERE w.balance > w.held AND NOT EXISTS (
                            SELECT 1 FROM wallet_db.wallet_ledger l WHERE l.member_id = w.member_id AND l.created_at >= :cutoff)
                        """)
                .sortKeys(Map.of("member_id", Order.ASCENDING))
                .parameterValues(Map.of("cutoff", Timestamp.from(WalletExpireService.cutoff(date))))
                .rowMapper((rs, row) -> rs.getLong("member_id"))
                .build();
    }
}
