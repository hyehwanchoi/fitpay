package com.payments.payment.application;

/** PG의 답. 예외 대신 값으로 받아서 세 경우를 모두 처리하게 한다. */
public record PgResult(Outcome outcome, String pgStatus, String code) {

    public enum Outcome {
        SUCCESS,
        REJECTED, // 확실히 안 됨 (카드 거절 등)
        UNKNOWN // 됐는지 모름 (시간 초과, PG 서버 오류)
    }

    public static PgResult success(String pgStatus) {
        return new PgResult(Outcome.SUCCESS, pgStatus, null);
    }

    public static PgResult rejected(String code) {
        return new PgResult(Outcome.REJECTED, null, code);
    }

    public static PgResult unknown(String code) {
        return new PgResult(Outcome.UNKNOWN, null, code);
    }
}
