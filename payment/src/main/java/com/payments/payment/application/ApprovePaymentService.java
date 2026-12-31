package com.payments.payment.application;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.LogContext;
import com.payments.common.Money;
import com.payments.payment.domain.Payment;
import com.payments.payment.domain.PaymentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 결제 승인의 순서. 트랜잭션 1, PG 호출, 트랜잭션 2. 여기에는 @Transactional을 붙이지 않는다. */
@Service
public class ApprovePaymentService {

    private static final Logger log = LoggerFactory.getLogger(ApprovePaymentService.class);

    private final PaymentService payments;
    private final PaymentRepository repository;
    private final PgPort pg;

    public ApprovePaymentService(PaymentService payments, PaymentRepository repository, PgPort pg) {
        this.payments = payments;
        this.repository = repository;
        this.pg = pg;
    }

    public Payment approve(Command cmd) {
        try (var a = LogContext.with("orderNo", cmd.orderNo());
                var b = LogContext.with("paymentKey", cmd.paymentKey())) {
            payments.start(
                    cmd.memberId(),
                    cmd.paymentKey(),
                    cmd.orderNo(),
                    cmd.amount(),
                    cmd.walletAmount());
            PgResult result =
                    cmd.amount().equals(Money.zero())
                            ? PgResult.success("DONE")
                            : pg.approve(cmd.paymentKey(), cmd.orderNo(), cmd.amount());
            Payment payment = finish(cmd, result);
            logResult(payment, result);
            if (payment.status() == PaymentStatus.FAILED) {
                throw new BusinessException(ErrorCode.PAYMENT_REJECTED);
            }
            return payment;
        }
    }

    private Payment finish(Command cmd, PgResult result) {
        try {
            return payments.finishApproval(cmd.paymentKey(), result);
        } catch (RuntimeException e) {
            if (result.outcome() == PgResult.Outcome.SUCCESS) {
                netCancel(cmd, e);
            }
            throw e;
        }
    }

    // PG는 승인했는데 우리가 저장하지 못했다. 고객의 돈부터 돌려준다.
    private void netCancel(Command cmd, RuntimeException cause) {
        try {
            if (!cmd.amount().equals(Money.zero())) {
                PgResult canceled =
                        pg.cancel(
                                cmd.paymentKey(),
                                "NET-" + cmd.orderNo(),
                                cmd.amount(),
                                "저장 실패로 자동 취소");
                if (canceled.outcome() != PgResult.Outcome.SUCCESS) {
                    throw new IllegalStateException("PG 취소 실패 " + canceled.code(), cause);
                }
            }
            payments.finishApproval(cmd.paymentKey(), PgResult.rejected("NET_CANCELED"));
            log.atInfo()
                    .addKeyValue("event.action", "payment.net_canceled")
                    .log("payment.net_canceled");
        } catch (RuntimeException e) {
            log.atError()
                    .addKeyValue("event.action", "payment.net_cancel_failed")
                    .addKeyValue("accent.amount", cmd.amount().amount())
                    .setCause(e)
                    .log("payment.net_cancel_failed");
            repository.insertRecovery(cmd.paymentKey(), cmd.amount(), "NET_CANCEL_FAILED");
        }
    }

    private static void logResult(Payment payment, PgResult result) {
        String action =
                switch (result.outcome()) {
                    case SUCCESS -> "payment.approved";
                    case REJECTED -> "payment.failed";
                    case UNKNOWN -> "payment.unknown";
                };
        log.atInfo()
                .addKeyValue("event.action", action)
                .addKeyValue("accent.amount", payment.amount().amount())
                .addKeyValue("accent.wallet_amount", payment.walletAmount().amount())
                .addKeyValue("accent.status.to", payment.status().name())
                .addKeyValue("error.code", result.code())
                .log(action);
    }

    public record Command(
            long memberId, String paymentKey, String orderNo, Money amount, Money walletAmount) {
        public Command(long memberId, String paymentKey, String orderNo, Money amount) {
            this(memberId, paymentKey, orderNo, amount, Money.zero());
        }
    }
}
