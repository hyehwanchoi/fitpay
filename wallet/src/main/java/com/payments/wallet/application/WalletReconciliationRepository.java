package com.payments.wallet.application;

import java.util.List;

public interface WalletReconciliationRepository {

    /** 원장을 모두 더한 값과 잔액이 다른 지갑. */
    List<BrokenWallet> findBroken();

    /** 묶인 금액과 보증금 기록의 합이 다른 지갑. */
    List<BrokenWallet> findBrokenHolds();

    record BrokenWallet(long memberId, long balance, long ledgerSum) {}
}
