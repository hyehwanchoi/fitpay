package com.payments.payment.domain;

import com.payments.common.Money;

/** 취소 요청 한 건. */
public record PaymentCancel(String cancelKey, String paymentKey, Money amount, String reason) {}
