package com.payments.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.Money;
import org.junit.jupiter.api.Test;

class PgReconcilerTest {

    static final PgReconciler.Row OURS = new PgReconciler.Row("pk-1", Money.of(10000), "DONE");

    @Test
    void 똑같으면_아무것도_없다() {
        assertThat(PgReconciler.compare(OURS, OURS)).isEmpty();
    }

    @Test
    void 우리에게만_있다() {
        assertThat(PgReconciler.compare(OURS, null)).contains(MismatchType.ONLY_OURS);
    }

    @Test
    void PG에만_있다() {
        assertThat(PgReconciler.compare(null, OURS)).contains(MismatchType.ONLY_PG);
    }

    @Test
    void 금액이_다르다() {
        assertThat(PgReconciler.compare(OURS, new PgReconciler.Row("pk-1", Money.of(9000), "DONE")))
                .contains(MismatchType.AMOUNT);
    }

    @Test
    void 상태가_다르다() {
        assertThat(
                        PgReconciler.compare(
                                OURS, new PgReconciler.Row("pk-1", Money.of(10000), "CANCELED")))
                .contains(MismatchType.STATUS);
    }
}
