package com.payments.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.Money;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.BatchRunner;
import com.payments.support.TestData;
import com.payments.wallet.application.DepositService;
import com.payments.wallet.application.WalletReconciliationRepository.BrokenWallet;
import com.payments.wallet.application.WalletReconciliationService;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class WalletReconciliationJobTest extends AbstractIntegrationTest {

    @Autowired WalletReconciliationService reconciliation;
    @Autowired DepositService deposits;
    @Autowired BatchRunner batch;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;

    @Test
    void 묶인_금액이_보증금_기록과_다르면_찾아내고_배치는_실패한다() {
        long good = data.member();
        long broken = data.member();
        deposits.hold(good, -good, Money.of(3000));
        deposits.hold(broken, -broken, Money.of(3000));
        jdbc.sql("UPDATE wallet_db.wallet SET held = 0 WHERE member_id = ?").param(broken).update();

        assertThat(reconciliation.findBrokenHolds())
                .extracting(BrokenWallet::memberId)
                .contains(broken)
                .doesNotContain(good);
        assertThat(
                        batch.run(
                                        "walletReconciliationJob",
                                        LocalDate.now(),
                                        Map.of("runId", UUID.randomUUID().toString()))
                                .getStatus())
                .isEqualTo(BatchStatus.FAILED);

        jdbc.sql("UPDATE wallet_db.wallet SET held = 3000 WHERE member_id = ?")
                .param(broken)
                .update();
    }
}
