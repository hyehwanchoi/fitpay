package com.payments.payment.domain;

/** 결제 상태. */
public enum PaymentStatus {
    READY,
    IN_PROGRESS,
    DONE,
    FAILED,
    UNKNOWN, // PG의 답을 받지 못함. 조회해서 확정한다.
    PARTIAL_CANCELED,
    CANCELED;

    public boolean canGoTo(PaymentStatus to) {
        return switch (this) {
            case READY -> to == IN_PROGRESS;
            case IN_PROGRESS -> to == DONE || to == FAILED || to == UNKNOWN;
            case UNKNOWN -> to == DONE || to == FAILED;
            case DONE, PARTIAL_CANCELED -> to == PARTIAL_CANCELED || to == CANCELED;
            case FAILED, CANCELED -> false;
        };
    }
}
