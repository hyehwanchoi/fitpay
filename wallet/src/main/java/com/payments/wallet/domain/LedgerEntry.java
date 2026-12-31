package com.payments.wallet.domain;

import com.payments.common.Money;

/** 원장 한 줄. 한번 적으면 고치지 않는다. */
public record LedgerEntry(
        String txId, LedgerType type, Money amount, Money balanceAfter, String originalTxId) {}
