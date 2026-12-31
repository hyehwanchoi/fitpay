package com.payments.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.Money;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.BatchRunner;
import com.payments.support.Concurrent;
import com.payments.support.TestData;
import com.payments.wallet.application.DepositService;
import com.payments.wallet.application.GiftCardService;
import com.payments.wallet.application.WalletExpireService;
import com.payments.wallet.application.WalletReconciliationRepository.BrokenWallet;
import com.payments.wallet.application.WalletReconciliationService;
import com.payments.wallet.application.WalletService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class WalletExpireTest extends AbstractIntegrationTest {

    @Autowired WalletExpireService expire;
    @Autowired WalletReconciliationService reconciliation;
    @Autowired GiftCardService giftCards;
    @Autowired WalletService wallets;
    @Autowired DepositService deposits;
    @Autowired BatchRunner batch;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;

    LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
    long member;

    @BeforeEach
    void dormant() {
        member = data.member();
        deposits.hold(member, -member, Money.of(10_000));
        lastUsed(today.minusYears(5).minusDays(1));
    }

    void lastUsed(LocalDate date) {
        jdbc.sql("UPDATE wallet_db.wallet_ledger SET created_at = ? WHERE member_id = ?")
                .params(date.atTime(12, 0), member)
                .update();
    }

    @Test
    void 오년_동안_안_쓴_핏머니는_사라지지만_보증금은_남는다() {
        expire.expireWallet(member, today);
        expire.expireWallet(member, today);

        assertThat(wallets.get(member).available()).isEqualTo(Money.zero());
        assertThat(wallets.get(member).held()).isEqualTo(Money.of(10_000));
        assertThat(reconciliation.findBroken())
                .extracting(BrokenWallet::memberId)
                .doesNotContain(member);
    }

    @Test
    void 딱_오년이면_아직_남는다() {
        lastUsed(today.minusYears(5));
        expire.expireWallet(member, today);

        assertThat(wallets.get(member).available()).isEqualTo(Money.of(90_000));
    }

    @Test
    void 결제와_겹쳐도_잔액이_음수가_되지_않는다() throws Exception {
        Concurrent.run(
                2,
                i -> {
                    if (i == 0) {
                        wallets.use(member, "USE-" + member, Money.of(50_000));
                    } else {
                        expire.expireWallet(member, today);
                    }
                });

        assertThat(wallets.get(member).available()).isIn(Money.zero(), Money.of(40_000));
        assertThat(reconciliation.findBroken())
                .extracting(BrokenWallet::memberId)
                .doesNotContain(member);
    }

    @Test
    void 배치가_상품권과_지갑을_함께_정리한다() {
        String code = "G-" + UUID.randomUUID().toString().substring(0, 20);
        giftCards.issue(code, Money.of(5000), Instant.now().minusSeconds(86_400));

        assertThat(
                        batch.run(
                                        "walletExpireJob",
                                        today,
                                        Map.of("runId", UUID.randomUUID().toString()))
                                .getStatus())
                .isEqualTo(BatchStatus.COMPLETED);

        assertThat(
                        jdbc.sql("SELECT status FROM wallet_db.gift_card WHERE code = ?")
                                .param(code)
                                .query(String.class)
                                .single())
                .isEqualTo("EXPIRED");
        assertThat(wallets.get(member).available()).isEqualTo(Money.zero());
    }
}
