package com.payments.wallet.application;

import com.payments.wallet.domain.Wallet;

public interface WalletRepository {

    /** 지갑이 없으면 빈 지갑을 돌려준다. */
    Wallet find(long memberId);

    /** 지갑이 없으면 만들고, 다른 요청이 못 건드리게 잠근다. */
    Wallet findForUpdate(long memberId);

    boolean hasLedger(String txId);

    /** 잔액과 새로 생긴 원장을 함께 저장한다. */
    void save(Wallet wallet);
}
