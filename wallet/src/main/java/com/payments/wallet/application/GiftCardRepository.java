package com.payments.wallet.application;

import com.payments.common.Money;
import java.time.Instant;
import java.util.Optional;

public interface GiftCardRepository {

    void issue(String code, Money amount, Instant expiresAt);

    /** 아직 안 쓴 상품권이면 내 것으로 만들고 금액을 돌려준다. 못 쓰면 비어 있다. */
    Optional<Money> redeem(String code, long memberId, Instant now);
}
