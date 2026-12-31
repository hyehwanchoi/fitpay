package com.payments.wallet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WalletTest {

    static final WalletPolicy POLICY = new WalletPolicy(Money.of(100_000), Money.of(50_000));

    Wallet wallet = Wallet.open(7L);

    @Test
    void 충전하고_쓰면_원장에_두_줄이_남는다() {
        wallet.charge("T1", Money.of(10_000), POLICY);
        wallet.use("T2", Money.of(3_000));

        assertThat(wallet.balance()).isEqualTo(Money.of(7_000));
        assertThat(wallet.entries())
                .extracting(LedgerEntry::balanceAfter)
                .containsExactly(Money.of(10_000), Money.of(7_000));
    }

    @Test
    void 잔액보다_많이_쓸_수_없다() {
        wallet.charge("T1", Money.of(1_000), POLICY);

        assertThatThrownBy(() -> wallet.use("T2", Money.of(1_001)))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.WALLET_INSUFFICIENT_BALANCE);
    }

    @ParameterizedTest
    @CsvSource({"50000, true", "50001, false"})
    void 한_번에_충전할_수_있는_금액이_있다(long amount, boolean ok) {
        assertThat(succeeds(() -> wallet.charge("T1", Money.of(amount), POLICY))).isEqualTo(ok);
    }

    @ParameterizedTest
    @CsvSource({"20000, true", "20001, false"})
    void 가질_수_있는_금액에도_한도가_있다(long amount, boolean ok) {
        wallet.charge("T1", Money.of(40_000), POLICY);
        wallet.charge("T2", Money.of(40_000), POLICY);

        assertThat(succeeds(() -> wallet.charge("T3", Money.of(amount), POLICY))).isEqualTo(ok);
    }

    @Test
    void 환불은_원래_거래를_가리킨다() {
        wallet.charge("T1", Money.of(5_000), POLICY);
        wallet.use("T2", Money.of(5_000));
        wallet.refund("T3", Money.of(5_000), "T2");

        assertThat(wallet.balance()).isEqualTo(Money.of(5_000));
        assertThat(wallet.entries().getLast().originalTxId()).isEqualTo("T2");
    }

    private static boolean succeeds(Runnable action) {
        try {
            action.run();
            return true;
        } catch (BusinessException e) {
            return false;
        }
    }
}
