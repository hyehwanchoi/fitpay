package com.payments.wallet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.BusinessException;
import com.payments.common.Money;
import org.junit.jupiter.api.Test;

class WalletHoldTest {

    Wallet wallet = new Wallet(7L, Money.of(10_000), Money.zero());

    @Test
    void 묶어도_잔액은_그대로지만_쓸_수는_없다() {
        wallet.hold("H1", Money.of(8_000));

        assertThat(wallet.balance()).isEqualTo(Money.of(10_000));
        assertThat(wallet.available()).isEqualTo(Money.of(2_000));
        assertThatThrownBy(() -> wallet.use("U1", Money.of(3_000)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 정상으로_돌려받으면_모두_풀린다() {
        wallet.hold("H1", Money.of(8_000));
        wallet.settleHold("H1", Money.of(8_000), Money.zero());

        assertThat(wallet.available()).isEqualTo(Money.of(10_000));
    }

    @Test
    void 파손이면_일부만_빼고_나머지는_푼다() {
        wallet.hold("H1", Money.of(8_000));
        wallet.settleHold("H1", Money.of(8_000), Money.of(3_000));

        assertThat(wallet.balance()).isEqualTo(Money.of(7_000));
        assertThat(wallet.held()).isEqualTo(Money.zero());
        assertThat(wallet.entries())
                .extracting(LedgerEntry::type)
                .containsExactly(LedgerType.HOLD, LedgerType.FORFEIT, LedgerType.RELEASE);
    }
}
