package com.payments.config.batch;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** CronJob으로 띄웠을 때, Job이 끝나면 성공이나 실패를 알리고 꺼진다. */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@ConditionalOnProperty("spring.batch.job.enabled")
class BatchExit implements ApplicationRunner {

    private final ApplicationContext context;

    BatchExit(ApplicationContext context) {
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        new Thread(() -> System.exit(SpringApplication.exit(context))).start();
    }
}
