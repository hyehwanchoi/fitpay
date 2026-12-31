package com.payments.payment.application;

import com.payments.common.LogContext;
import com.payments.common.Money;
import com.payments.payment.domain.Payment;
import com.payments.payment.domain.PaymentCancel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.stereotype.Service;

/** 결제 취소의 순서. 승인과 똑같이 적고, 부르고, 다시 적는다. */
@Service
public class CancelPaymentService {

    private static final Logger log = LoggerFactory.getLogger(CancelPaymentService.class);

    private final PaymentService payments;
    private final PgPort pg;

    public CancelPaymentService(PaymentService payments, PgPort pg) {
        this.payments = payments;
        this.pg = pg;
    }

    public Payment cancelAll(long memberId, String paymentKey, String reason) {
        return send(payments.requestCancelAll(memberId, paymentKey, reason));
    }

    /** 신청은 그대로 두고 돈만 일부 돌려준다. 학원이 쓴다. */
    public Payment refundPart(String paymentKey, Money amount, String reason) {
        return send(payments.requestCancel(paymentKey, amount, reason));
    }

    /** 답을 못 받은 취소를 같은 키로 다시 보낸다. */
    Payment send(PaymentCancel cancel) {
        try (var a = LogContext.with("paymentKey", cancel.paymentKey());
                var b = LogContext.with("cancelKey", cancel.cancelKey())) {
            PgResult result =
                    cancel.amount().equals(Money.zero())
                            ? PgResult.success("CANCELED")
                            : pg.cancel(
                                    cancel.paymentKey(),
                                    cancel.cancelKey(),
                                    cancel.amount(),
                                    cancel.reason());
            Payment payment = payments.finishCancel(cancel, result);
            String action =
                    switch (result.outcome()) {
                        case SUCCESS -> "payment.canceled";
                        case REJECTED -> "payment.cancel_rejected";
                        case UNKNOWN -> "payment.cancel_unknown";
                    };
            log.atLevel(result.outcome() == PgResult.Outcome.REJECTED ? Level.ERROR : Level.INFO)
                    .addKeyValue("event.action", action)
                    .addKeyValue("accent.amount", cancel.amount().amount())
                    .addKeyValue("error.code", result.code())
                    .log(action);
            return payment;
        }
    }
}
