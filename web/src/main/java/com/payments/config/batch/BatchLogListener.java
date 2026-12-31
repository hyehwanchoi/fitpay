package com.payments.config.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.listener.JobExecutionListener;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.stereotype.Component;

/** 모든 Job의 시작과 끝을 같은 모양으로 남긴다. */
@Component
@ConditionalOnClass(JobExecutionListener.class)
class BatchLogListener implements JobExecutionListener {

    private static final Logger log = LoggerFactory.getLogger(BatchLogListener.class);

    @Override
    public void beforeJob(JobExecution job) {
        MDC.put("jobName", job.getJobInstance().getJobName());
        MDC.put("targetDate", String.valueOf(job.getJobParameters().getLocalDate("targetDate")));
    }

    @Override
    public void afterJob(JobExecution job) {
        for (StepExecution step : job.getStepExecutions()) {
            log.atInfo()
                    .addKeyValue("event.action", "batch.step_finished")
                    .addKeyValue("step", step.getStepName())
                    .addKeyValue("read", step.getReadCount())
                    .addKeyValue("write", step.getWriteCount())
                    .addKeyValue("skip", step.getSkipCount())
                    .log("batch.step_finished");
        }
        boolean ok = job.getStatus() == BatchStatus.COMPLETED;
        log.atLevel(ok ? Level.INFO : Level.ERROR)
                .addKeyValue("event.action", "batch.job_finished")
                .addKeyValue("status", job.getStatus())
                .log("batch.job_finished");
        MDC.remove("jobName");
        MDC.remove("targetDate");
    }
}
