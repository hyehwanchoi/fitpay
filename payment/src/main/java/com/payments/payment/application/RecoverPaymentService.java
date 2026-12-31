package com.payments.payment.application;

import com.payments.common.LogContext;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 결과를 모르는 결제와 취소를 PG에 물어봐서 확정한다. */
@Service
public class RecoverPaymentService {

    private static final Logger log = LoggerFactory.getLogger(RecoverPaymentService.class);
    private static final int LIMIT = 100;

    private final PaymentRepository repository;
    private final PaymentService payments;
    private final CancelPaymentService cancels;
    private final PgPort pg;

    public RecoverPaymentService(
            PaymentRepository repository,
            PaymentService payments,
            CancelPaymentService cancels,
            PgPort pg) {
        this.repository = repository;
        this.payments = payments;
        this.cancels = cancels;
        this.pg = pg;
    }

    public void recover(Instant before) {
        repository
                .findUnresolved(before, LIMIT)
                .forEach(p -> safely(p.paymentKey(), () -> resolve(p.paymentKey())));
        repository
                .findUnresolvedCancels(before, LIMIT)
                .forEach(c -> safely(c.paymentKey(), () -> cancels.send(c)));
    }

    /** PG에 물어보고 승인인지 거절인지 정리한다. 답이 없으면 UNKNOWN. */
    public PgResult ask(String paymentKey) {
        PgResult found = pg.find(paymentKey);
        if (found.outcome() == PgResult.Outcome.UNKNOWN || "DONE".equals(found.pgStatus())) {
            return found;
        }
        return PgResult.rejected(found.code() == null ? "PG_" + found.pgStatus() : found.code());
    }

    private void resolve(String paymentKey) {
        PgResult result = ask(paymentKey);
        if (result.outcome() == PgResult.Outcome.UNKNOWN) {
            return; // 아직도 모른다. 다음에 다시 물어본다.
        }
        var payment = payments.finishApproval(paymentKey, result);
        log.atInfo()
                .addKeyValue("event.action", "payment.resolved")
                .addKeyValue("accent.status.to", payment.status().name())
                .log("payment.resolved");
    }

    // 한 건이 실패해도 나머지는 계속한다.
    private void safely(String paymentKey, Runnable work) {
        try (var ignored = LogContext.with("paymentKey", paymentKey)) {
            work.run();
        } catch (RuntimeException e) {
            log.atWarn()
                    .addKeyValue("event.action", "payment.resolve_failed")
                    .setCause(e)
                    .log("payment.resolve_failed");
        }
    }
}
