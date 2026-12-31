package com.payments.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.Money;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import com.payments.support.TestData;
import com.payments.wallet.application.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class WalletConcurrencyTest extends AbstractIntegrationTest {

    @Autowired WalletService wallets;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;

    @Test
    void 백_번_동시에_써도_정확히_백_번만_줄어든다() throws Exception {
        long member = data.newMember();
        wallets.charge(member, Money.of(10_000));

        var failures =
                Concurrent.run(
                        100, i -> wallets.use(member, "USE-" + member + "-" + i, Money.of(100)));

        assertThat(failures).isEmpty();
        assertThat(wallets.get(member).balance()).isEqualTo(Money.zero());
    }

    @Test
    void 충전과_사용이_섞여도_원장과_잔액이_같다() throws Exception {
        long member = data.newMember();
        wallets.charge(member, Money.of(10_000));

        Concurrent.run(
                50,
                i -> {
                    if (i % 2 == 0) {
                        wallets.charge(member, Money.of(1_000));
                    } else {
                        wallets.use(member, "USE-" + member + "-" + i, Money.of(300));
                    }
                });

        long ledger =
                jdbc.sql(
                                """
                                SELECT SUM(IF(type = 'CHARGE', amount, -amount))
                                FROM wallet_db.wallet_ledger
                                WHERE member_id = ?
                                """)
                        .param(member)
                        .query(Long.class)
                        .single();
        assertThat(wallets.get(member).balance())
                .isEqualTo(Money.of(ledger))
                .isEqualTo(Money.of(27_500));
    }
}
