package com.payments.member;

/** 아직 끝나지 않은 대여가 있는지 물어본다. */
public interface ActiveOrderPort {
    boolean hasActiveOrder(long memberId);
}
