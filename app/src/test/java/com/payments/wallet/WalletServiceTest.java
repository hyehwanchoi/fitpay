package com.payments.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.LogCapture;
import com.payments.support.TestData;
import com.payments.wallet.application.WalletRepository;
import com.payments.wallet.application.WalletService;
import java.lang.reflect.Method;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class WalletServiceTest extends AbstractIntegrationTest {

    @Autowired WalletService wallets;
    @Autowired TestData data;

    long member;

    @BeforeEach
    void setUp() {
        member = data.newMember();
    }

    @Test
    void 충전하면_잔액이_늘고_로그가_한_줄_남는다() {
        try (var logs = new LogCapture()) {
            wallets.charge(member, Money.of(10_000));

            assertThat(wallets.get(member).balance()).isEqualTo(Money.of(10_000));
            assertThat(logs.events("wallet.charged")).hasSize(1);
        }
    }

    @Test
    void 같은_환불이_두_번_와도_한_번만_된다() {
        wallets.charge(member, Money.of(10_000));
        wallets.use(member, "USE-" + member, Money.of(4_000));
        wallets.refund(member, "REFUND-" + member, Money.of(4_000), "USE-" + member);

        assertThatThrownBy(
                        () ->
                                wallets.refund(
                                        member,
                                        "REFUND-" + member,
                                        Money.of(4_000),
                                        "USE-" + member))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.WALLET_DUPLICATED_TX);
        assertThat(wallets.get(member).balance()).isEqualTo(Money.of(10_000));
    }

    @Test
    void 원장을_고치거나_지우는_메서드가_없다() {
        assertThat(WalletRepository.class.getMethods())
                .extracting(Method::getName)
                .containsExactlyInAnyOrder("find", "findForUpdate", "save", "hasLedger");
    }
}
