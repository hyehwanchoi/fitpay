package com.payments.common;

public enum ErrorCode {
    WALLET_INSUFFICIENT_BALANCE("잔액이 부족합니다");

    private final String message;

    ErrorCode(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }
}
