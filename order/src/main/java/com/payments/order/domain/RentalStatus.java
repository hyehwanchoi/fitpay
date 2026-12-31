package com.payments.order.domain;

/** 빌린 책 한 권의 상태. */
public enum RentalStatus {
    REQUESTED, // 신청함, 결제 전
    PAID, // 결제 완료, 출고 대기
    SHIPPED, // 택배 발송
    RENTED, // 배송 완료, 대여 중
    OVERDUE, // 연체
    RETURNED, // 학원 도착, 검수 전
    CLOSED, // 검수 정상
    DAMAGED, // 파손
    LOST, // 분실
    CANCELED;

    public boolean canGoTo(RentalStatus to) {
        return switch (this) {
            case REQUESTED -> to == PAID || to == CANCELED;
            case PAID -> to == SHIPPED || to == CANCELED;
            case SHIPPED -> to == RENTED;
            case RENTED -> to == RETURNED || to == OVERDUE;
            case OVERDUE -> to == RETURNED || to == LOST;
            case RETURNED -> to == CLOSED || to == DAMAGED || to == LOST;
            case CLOSED, DAMAGED, LOST, CANCELED -> false;
        };
    }

    /** 아직 회원과 학원 사이에 끝나지 않은 일이 있는 상태인가. */
    public boolean isActive() {
        return !(this == CLOSED || this == DAMAGED || this == LOST || this == CANCELED);
    }
}
