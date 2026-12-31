package com.payments.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import com.payments.support.TestData;
import com.payments.wallet.application.GiftCardService;
import com.payments.wallet.application.WalletService;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class GiftCardServiceTest extends AbstractIntegrationTest {

    @Autowired GiftCardService giftCards;
    @Autowired WalletService wallets;
    @Autowired TestData data;

    String code = "GIFT-" + UUID.randomUUID();

    @Test
    void 동시에_등록해도_한_명만_받는다() throws Exception {
        giftCards.issue(code, Money.of(5_000), Instant.now().plusSeconds(60));
        long[] members = {data.newMember(), data.newMember()};

        var failures = Concurrent.run(2, i -> giftCards.redeem(members[i], code));

        assertThat(failures)
                .singleElement()
                .extracting("errorCode")
                .isEqualTo(ErrorCode.GIFT_CARD_NOT_USABLE);
        assertThat(wallets.get(members[0]).balance().plus(wallets.get(members[1]).balance()))
                .isEqualTo(Money.of(5_000));
    }

    @Test
    void 기한이_지나면_쓸_수_없다() {
        giftCards.issue(code, Money.of(5_000), Instant.now().minusSeconds(1));

        assertThatThrownBy(() -> giftCards.redeem(data.member(), code))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.GIFT_CARD_NOT_USABLE);
    }
}
