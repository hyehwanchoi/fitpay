package com.payments.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BusinessExceptionTest {

    @Test
    void 에러_코드의_기본_메시지를_가진다() {
        BusinessException e = new BusinessException(ErrorCode.WALLET_INSUFFICIENT_BALANCE);

        assertThat(e.errorCode()).isEqualTo(ErrorCode.WALLET_INSUFFICIENT_BALANCE);
        assertThat(e).hasMessage("잔액이 부족합니다");
    }

    @Test
    void 자세한_메시지를_따로_넣을_수_있다() {
        BusinessException e =
                new BusinessException(
                        ErrorCode.WALLET_INSUFFICIENT_BALANCE, "요청 금액 15000원, 잔액 12000원");

        assertThat(e.errorCode()).isEqualTo(ErrorCode.WALLET_INSUFFICIENT_BALANCE);
        assertThat(e).hasMessage("요청 금액 15000원, 잔액 12000원");
    }
}
