package com.payments.wallet.application;

import java.time.Instant;

public interface WalletExpireRepository {

    int expireGiftCards(Instant now);

    /** 이 시각 이후로 거래가 한 번도 없었는가. */
    boolean isUnusedSince(long memberId, Instant cutoff);
}
