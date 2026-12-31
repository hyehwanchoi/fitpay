package com.payments.payment.domain;

import com.payments.common.Money;
import java.util.Optional;

/** 우리 기록과 PG 기록 한 쌍을 비교한다. 한쪽이 없으면 null을 넣는다. */
public final class PgReconciler {

    public record Row(String paymentKey, Money amount, String status) {}

    public static Optional<MismatchType> compare(Row ours, Row pg) {
        if (pg == null) {
            return Optional.of(MismatchType.ONLY_OURS);
        }
        if (ours == null) {
            return Optional.of(MismatchType.ONLY_PG);
        }
        if (!ours.amount().equals(pg.amount())) {
            return Optional.of(MismatchType.AMOUNT);
        }
        return ours.status().equals(pg.status())
                ? Optional.empty()
                : Optional.of(MismatchType.STATUS);
    }

    private PgReconciler() {}
}
