package com.payments.wallet.adapter;

import com.payments.wallet.application.WalletReconciliationRepository.BrokenWallet;
import com.payments.wallet.application.WalletReconciliationService;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.listener.JobExecutionListener;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/** 매일 밤 잔액과 보증금을 기록과 맞춰 본다. 어긋나면 실패로 끝낸다. */
@Configuration
class WalletReconciliationJobConfig {

    @Bean
    Job walletReconciliationJob(
            JobRepository repository,
            PlatformTransactionManager tx,
            WalletReconciliationService service,
            JobExecutionListener listener) {
        Step balance = check("checkBalance", repository, tx, service::findBroken);
        Step holds = check("checkHolds", repository, tx, service::findBrokenHolds);
        return new JobBuilder("walletReconciliationJob", repository)
                .listener(listener)
                .start(balance)
                .next(holds)
                .build();
    }

    private static Step check(
            String name,
            JobRepository repository,
            PlatformTransactionManager tx,
            Supplier<List<BrokenWallet>> find) {
        return new StepBuilder(name, repository)
                .tasklet(
                        (step, context) -> {
                            var broken = find.get();
                            if (!broken.isEmpty()) {
                                throw new IllegalStateException(
                                        "맞지 않는 지갑이 " + broken.size() + "개 있습니다");
                            }
                            return RepeatStatus.FINISHED;
                        },
                        tx)
                .build();
    }
}
