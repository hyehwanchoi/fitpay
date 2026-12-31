package com.payments.wallet.application;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.wallet.domain.Wallet;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class GiftCardService {

    private final GiftCardRepository giftCards;
    private final WalletService wallets;
    private final Clock clock;

    public GiftCardService(GiftCardRepository giftCards, WalletService wallets, Clock clock) {
        this.giftCards = giftCards;
        this.wallets = wallets;
        this.clock = clock;
    }

    public void issue(String code, Money amount, Instant expiresAt) {
        giftCards.issue(code, amount, expiresAt);
    }

    public Wallet redeem(long memberId, String code) {
        Money amount =
                giftCards
                        .redeem(code, memberId, clock.instant())
                        .orElseThrow(() -> new BusinessException(ErrorCode.GIFT_CARD_NOT_USABLE));
        return wallets.addGiftCard(memberId, code, amount);
    }
}
