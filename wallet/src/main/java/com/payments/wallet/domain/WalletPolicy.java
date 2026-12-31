package com.payments.wallet.domain;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;

/** 지갑 한도. 법과 회사 정책에 따라 바뀌므로 지갑 규칙과 나눠 둔다. */
public record WalletPolicy(Money maxBalance, Money maxChargeAtOnce) {

    public static final WalletPolicy DEFAULT =
            new WalletPolicy(Money.of(2_000_000), Money.of(500_000));

    void check(Money amount, Money balanceAfter) {
        if (!maxChargeAtOnce.isGreaterThanOrEqual(amount)
                || !maxBalance.isGreaterThanOrEqual(balanceAfter)) {
            throw new BusinessException(ErrorCode.WALLET_LIMIT_EXCEEDED);
        }
    }
}
