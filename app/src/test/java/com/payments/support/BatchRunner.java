package com.payments.support;

import java.time.LocalDate;
import java.util.Map;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.stereotype.Component;

/** 테스트에서 Job을 이름과 날짜로 실행한다. */
@Component
public class BatchRunner {

    private final JobOperator operator;
    private final Map<String, Job> jobs;

    public BatchRunner(JobOperator operator, Map<String, Job> jobs) {
        this.operator = operator;
        this.jobs = jobs;
    }

    public JobExecution run(String job, LocalDate date) {
        return run(job, date, Map.of());
    }

    public JobExecution run(String job, LocalDate date, Map<String, String> more) {
        var params = new JobParametersBuilder().addLocalDate("targetDate", date);
        more.forEach(params::addString);
        try {
            return operator.start(jobs.get(job), params.toJobParameters());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
