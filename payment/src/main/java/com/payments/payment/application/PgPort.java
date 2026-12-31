package com.payments.payment.application;

import com.payments.common.Money;

/** 결제 대행사(PG)에게 부탁하는 일. 어느 회사인지는 여기서 모른다. */
public interface PgPort {

    PgResult approve(String paymentKey, String orderNo, Money amount);

    /** cancelKey가 같으면 여러 번 불러도 한 번만 취소된다. */
    PgResult cancel(String paymentKey, String cancelKey, Money amount, String reason);

    PgResult find(String paymentKey);
}
