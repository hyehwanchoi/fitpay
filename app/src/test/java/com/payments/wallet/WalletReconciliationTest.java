package com.payments.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.support.AbstractIntegrationTest;
import com.payments.support.TestData;
import com.payments.wallet.application.WalletReconciliationRepository.BrokenWallet;
import com.payments.wallet.application.WalletReconciliationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class WalletReconciliationTest extends AbstractIntegrationTest {

    @Autowired WalletReconciliationService reconciliation;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;

    @Test
    void 원장과_다른_지갑만_찾아낸다() {
        long good = data.member();
        long broken = data.member();
        jdbc.sql("UPDATE wallet_db.wallet SET balance = balance + 1 WHERE member_id = ?")
                .param(broken)
                .update();

        assertThat(reconciliation.findBroken())
                .extracting(BrokenWallet::memberId)
                .contains(broken)
                .doesNotContain(good);

        jdbc.sql("UPDATE wallet_db.wallet SET balance = balance - 1 WHERE member_id = ?")
                .param(broken)
                .update();
    }
}
