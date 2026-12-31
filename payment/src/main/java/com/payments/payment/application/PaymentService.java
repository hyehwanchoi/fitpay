package com.payments.payment.application;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.payment.domain.Payment;
import com.payments.payment.domain.PaymentCancel;
import com.payments.payment.domain.PaymentStatus;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 결제의 DB 작업. 메서드 하나가 트랜잭션 하나다. PG는 절대 부르지 않는다. */
@Service
@Transactional
public class PaymentService {

    private final PaymentRepository payments;
    private final OrderPort orders;
    private final WalletPort wallets;

    public PaymentService(PaymentRepository payments, OrderPort orders, WalletPort wallets) {
        this.payments = payments;
        this.orders = orders;
        this.wallets = wallets;
    }

    /** 첫 번째 트랜잭션: 금액을 확인하고 자리를 잡는다. */
    public void start(
            long memberId, String paymentKey, String orderNo, Money amount, Money walletAmount) {
        Money expected = orders.startPayment(memberId, orderNo);
        if (!expected.equals(amount.plus(walletAmount))) {
            throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }
        payments.insert(Payment.start(paymentKey, orderNo, memberId, amount, walletAmount));
        if (!walletAmount.equals(Money.zero())) {
            wallets.use(memberId, paymentKey, walletAmount);
        }
    }

    /** 두 번째 트랜잭션: PG의 답을 적는다. */
    public Payment finishApproval(String paymentKey, PgResult result) {
        Payment payment = payments.findForUpdate(paymentKey).orElseThrow();
        switch (result.outcome()) {
            case SUCCESS -> {
                payment.approve("APPROVED");
                orders.markPaid(payment.orderNo());
            }
            case REJECTED -> {
                payment.fail(result.code());
                refundWallet(payment);
                orders.markPaymentFailed(payment.orderNo(), result.code());
            }
            case UNKNOWN -> payment.markUnknown(result.code());
        }
        payments.update(payment);
        return payment;
    }

    /** 전액 취소를 시작한다. 책이 나가지 못하게 신청부터 취소한다. */
    public PaymentCancel requestCancelAll(long memberId, String paymentKey, String reason) {
        Payment payment = get(memberId, paymentKey);
        orders.cancelPaid(memberId, payment.orderNo());
        refundWallet(payment);
        return requestCancel(paymentKey, null, reason);
    }

    private void refundWallet(Payment payment) {
        if (!payment.walletAmount().equals(Money.zero())) {
            wallets.refund(payment.memberId(), payment.paymentKey(), payment.walletAmount());
        }
    }

    /** 일부만 돌려준다. amount가 없으면 남은 금액 전부. */
    public PaymentCancel requestCancel(String paymentKey, Money amount, String reason) {
        Payment payment =
                payments.findForUpdate(paymentKey)
                        .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));
        PaymentCancel cancel =
                new PaymentCancel(
                        "C-" + UUID.randomUUID(),
                        paymentKey,
                        amount == null ? payment.cancelableAmount() : amount,
                        reason);
        payment.requestCancel(cancel.amount());
        payments.update(payment);
        payments.insertCancel(cancel);
        return cancel;
    }

    public Payment finishCancel(PaymentCancel cancel, PgResult result) {
        Payment payment = payments.findForUpdate(cancel.paymentKey()).orElseThrow();
        if (result.outcome() == PgResult.Outcome.UNKNOWN) {
            return payment; // 금액을 잡아 둔 채로 둔다. 6주차에 같은 키로 다시 보낸다.
        }
        boolean done = result.outcome() == PgResult.Outcome.SUCCESS;
        if (payments.finishCancel(cancel.cancelKey(), done)) {
            if (done) {
                payment.completeCancel(cancel.amount());
            } else {
                payment.rejectCancel(cancel.amount());
            }
            payments.update(payment);
        }
        return payment;
    }

    @Transactional(readOnly = true)
    public PaymentStatus status(String paymentKey) {
        return payments.find(paymentKey)
                .map(Payment::status)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Payment get(long memberId, String paymentKey) {
        return payments.find(paymentKey)
                .filter(p -> p.memberId() == memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));
    }
}
