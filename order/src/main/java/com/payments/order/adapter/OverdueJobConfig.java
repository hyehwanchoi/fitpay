package com.payments.order.adapter;

import com.payments.common.BusinessException;
import com.payments.order.application.OverdueService;
import java.time.LocalDate;
import java.util.Map;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/** 기한이 지난 책을 찾아 하루치씩 처리한다. */
@Configuration
public class OverdueJobConfig {

    private static final Logger log = LoggerFactory.getLogger(OverdueJobConfig.class);
    private static final int CHUNK = 100;

    private final JobRepository repository;
    private final PlatformTransactionManager tx;
    private final OverdueService service;

    OverdueJobConfig(
            JobRepository repository, PlatformTransactionManager tx, OverdueService service) {
        this.repository = repository;
        this.tx = tx;
        this.service = service;
    }

    @Bean
    Job overdueJob(Step processOverdue, JobExecutionListener listener) {
        return new JobBuilder("overdueJob", repository)
                .listener(listener)
                .start(processOverdue)
                .build();
    }

    @Bean
    @JobScope
    Step processOverdue(
            @Value("#{jobParameters['targetDate']}") LocalDate date,
            JdbcPagingItemReader<Long> overdueReader) {
        return new StepBuilder("processOverdue", repository)
                .<Long, Long>chunk(CHUNK)
                .transactionManager(tx)
                .reader(overdueReader)
                .writer(lineIds -> lineIds.forEach(id -> process(id, date)))
                .build();
    }

    private void process(long lineId, LocalDate date) {
        try {
            service.process(lineId, date);
        } catch (BusinessException e) {
            // 처리하는 순간 반납됐다. 이 책만 건너뛴다. DB 오류 같은 다른 예외는 그대로 실패시킨다.
            log.atWarn()
                    .addKeyValue("event.action", "rental.overdue_skipped")
                    .addKeyValue("orderLineId", lineId)
                    .log("rental.overdue_skipped");
        }
    }

    @Bean
    @StepScope
    JdbcPagingItemReader<Long> overdueReader(
            DataSource db, @Value("#{jobParameters['targetDate']}") LocalDate date)
            throws Exception {
        return new JdbcPagingItemReaderBuilder<Long>()
                .name("overdueReader")
                .dataSource(db)
                .pageSize(CHUNK)
                .selectClause("SELECT id")
                .fromClause("FROM order_db.order_line")
                .whereClause("WHERE status IN ('RENTED', 'OVERDUE') AND due_date < :date")
                .sortKeys(Map.of("id", Order.ASCENDING))
                .parameterValues(Map.of("date", date))
                .rowMapper((rs, row) -> rs.getLong("id"))
                .build();
    }
}
