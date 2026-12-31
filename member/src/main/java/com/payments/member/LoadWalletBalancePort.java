package com.payments.member;

import com.payments.common.Money;

/** 회원의 핏머니 잔액을 물어본다. 지갑 모듈을 직접 알지 않기 위한 창구. */
public interface LoadWalletBalancePort {
    Money balanceOf(long memberId);
}
