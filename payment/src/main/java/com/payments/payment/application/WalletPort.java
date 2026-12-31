package com.payments.payment.application;

import com.payments.common.Money;

/** 결제가 지갑에게 부탁하는 일. */
public interface WalletPort {

    void use(long memberId, String paymentKey, Money amount);

    /** 이 결제에 쓴 핏머니를 돌려준다. */
    void refund(long memberId, String paymentKey, Money amount);
}
