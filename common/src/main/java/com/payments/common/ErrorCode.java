package com.payments.common;

public enum ErrorCode {
    INTERNAL_ERROR(500, "잠시 후 다시 시도해 주세요"),
    INVALID_INPUT(400, "입력값이 올바르지 않습니다"),
    AUTH_UNAUTHORIZED(401, "로그인이 필요합니다"),
    AUTH_INVALID_CREDENTIALS(401, "이메일 또는 비밀번호가 맞지 않습니다"),
    AUTH_FORBIDDEN(403, "권한이 없습니다"),
    MEMBER_NOT_FOUND(404, "회원을 찾을 수 없습니다"),
    MEMBER_EMAIL_DUPLICATED(409, "이미 가입한 이메일입니다"),
    MEMBER_NOT_ACTIVE(403, "탈퇴한 회원입니다"),
    MEMBER_HAS_BALANCE(409, "핏머니 잔액을 먼저 환불받아 주세요"),
    MEMBER_HAS_ACTIVE_ORDER(409, "빌린 책을 모두 반납한 뒤 탈퇴할 수 있습니다"),
    CONCURRENT_UPDATE(409, "다른 곳에서 먼저 수정했습니다. 새로 고친 뒤 다시 해 주세요"),
    PRODUCT_NOT_FOUND(404, "책을 찾을 수 없습니다"),
    PRODUCT_NOT_ON_RENTAL(409, "대여를 중지한 책입니다"),
    PRODUCT_OUT_OF_STOCK(409, "빌릴 수 있는 책이 없습니다"),
    DROP_UNAVAILABLE(503, "선착순 신청을 잠시 받을 수 없습니다"),
    ORDER_NOT_FOUND(404, "대여 신청을 찾을 수 없습니다"),
    ORDER_EXPIRED(409, "결제 시간이 지났습니다. 다시 신청해 주세요"),
    ORDER_ALREADY_RENTING(409, "이미 빌리고 있는 책입니다"),
    ILLEGAL_STATE_TRANSITION(409, "지금 상태에서는 할 수 없습니다"),
    IDEMPOTENCY_KEY_REQUIRED(400, "Idempotency-Key 헤더가 필요합니다"),
    IDEMPOTENCY_IN_PROGRESS(409, "같은 요청을 처리하고 있습니다. 잠시 후 확인해 주세요"),
    IDEMPOTENCY_KEY_REUSED(422, "같은 키로 다른 요청을 보낼 수 없습니다"),
    PAYMENT_NOT_FOUND(404, "결제를 찾을 수 없습니다"),
    PAYMENT_ALREADY_EXISTS(409, "이미 처리한 결제입니다"),
    PAYMENT_AMOUNT_MISMATCH(400, "결제 금액이 신청 금액과 다릅니다"),
    PAYMENT_REJECTED(402, "카드 승인이 거절됐습니다. 다른 카드로 다시 해 주세요"),
    PAYMENT_CANCEL_EXCEEDED(409, "취소할 수 있는 금액을 넘었습니다"),
    SERVICE_UNAVAILABLE(503, "잠시 후 다시 시도해 주세요"),
    CLOSING_CONFIRMED(409, "이미 확정한 날짜는 다시 마감할 수 없습니다"),
    CLOSING_NOT_MATCHED(409, "마감한 뒤 들어온 거래가 있습니다. 다시 마감해 주세요"),
    WALLET_LIMIT_EXCEEDED(409, "충전 한도를 넘었습니다"),
    WALLET_DUPLICATED_TX(409, "이미 처리한 거래입니다"),
    GIFT_CARD_NOT_USABLE(409, "쓸 수 없는 상품권입니다"),
    WALLET_INSUFFICIENT_BALANCE(409, "잔액이 부족합니다");

    private final int status;
    private final String message;

    ErrorCode(int status, String message) {
        this.status = status;
        this.message = message;
    }

    public int status() {
        return status;
    }

    public String message() {
        return message;
    }
}
