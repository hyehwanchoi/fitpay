package com.payments.order.application;

/** 신청이 회원에게 부탁하는 일. */
public interface MemberPort {

    /** 탈퇴한 회원이면 예외. */
    void requireActive(long memberId);
}
