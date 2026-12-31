package com.payments.order.domain;

/** 대여 신청의 상태. */
public enum OrderStatus {
    CREATED,
    PAYMENT_PENDING,
    PAID,
    PAYMENT_FAILED,
    CANCELED,
    EXPIRED;

    public boolean canGoTo(OrderStatus to) {
        return switch (this) {
            case CREATED, PAYMENT_FAILED ->
                    to == PAYMENT_PENDING || to == CANCELED || to == EXPIRED;
            case PAYMENT_PENDING -> to == PAID || to == PAYMENT_FAILED;
            case PAID -> to == CANCELED;
            case CANCELED, EXPIRED -> false;
        };
    }
}
