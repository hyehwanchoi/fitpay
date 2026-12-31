package com.payments.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
import com.payments.common.Money;
import org.junit.jupiter.api.Test;

class PaymentTest {

    Payment payment = Payment.start("pk-1", "O-1", 7L, Money.of(10000));

    @Test
    void 만들자마자_진행_중이_된다() {
        assertThat(payment.status()).isEqualTo(PaymentStatus.IN_PROGRESS);
        assertThat(payment.changes())
                .containsExactly(new PaymentStatusChange("READY", "IN_PROGRESS", "START"));
    }

    @Test
    void 나눠서_취소하면_남은_금액이_줄어든다() {
        payment.approve("APPROVED");
        cancel(3000);
        assertThat(payment.status()).isEqualTo(PaymentStatus.PARTIAL_CANCELED);
        assertThat(payment.cancelableAmount()).isEqualTo(Money.of(7000));

        cancel(7000);
        assertThat(payment.status()).isEqualTo(PaymentStatus.CANCELED);
    }

    @Test
    void 취소를_요청한_금액은_바로_빠진다() {
        payment.approve("APPROVED");
        payment.requestCancel(Money.of(6000));

        assertThatThrownBy(() -> payment.requestCancel(Money.of(6000)))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_CANCEL_EXCEEDED);
    }

    @Test
    void 취소가_거절되면_다시_취소할_수_있다() {
        payment.approve("APPROVED");
        payment.requestCancel(Money.of(6000));
        payment.rejectCancel(Money.of(6000));

        assertThat(payment.cancelableAmount()).isEqualTo(Money.of(10000));
    }

    @Test
    void 승인되지_않은_결제는_취소할_수_없다() {
        assertThatThrownBy(() -> payment.requestCancel(Money.of(1000)))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ILLEGAL_STATE_TRANSITION);
    }

    private void cancel(long amount) {
        payment.requestCancel(Money.of(amount));
        payment.completeCancel(Money.of(amount));
    }
}
