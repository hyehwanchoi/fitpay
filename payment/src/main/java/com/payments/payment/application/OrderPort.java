package com.payments.payment.application;

import com.payments.common.Money;

/** 결제가 대여 신청에게 부탁하는 일. */
public interface OrderPort {

    /** 결제를 시작한다고 알리고, 받아야 할 금액을 돌려받는다. */
    Money startPayment(long memberId, String orderNo);

    void markPaid(String orderNo);

    void markPaymentFailed(String orderNo, String reason);

    /** 출고 전이면 신청을 취소하고 책을 돌려놓는다. */
    void cancelPaid(long memberId, String orderNo);
}
