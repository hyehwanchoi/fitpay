package com.payments.payment.domain;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import java.util.ArrayList;
import java.util.List;

/** 카드 결제 한 건. */
public class Payment {

    private final Long id;
    private final String paymentKey;
    private final String orderNo;
    private final long memberId;
    private final Money amount; // 카드
    private final Money walletAmount; // 핏머니
    private Money canceledAmount;
    private Money cancelingAmount;
    private PaymentStatus status;
    private final List<PaymentStatusChange> changes = new ArrayList<>();

    /** 저장소가 읽어 올 때 쓴다. 새로 만들 때는 start를 쓴다. */
    public Payment(
            Long id,
            String paymentKey,
            String orderNo,
            long memberId,
            Money amount,
            Money walletAmount,
            Money canceledAmount,
            Money cancelingAmount,
            PaymentStatus status) {
        this.id = id;
        this.paymentKey = paymentKey;
        this.orderNo = orderNo;
        this.memberId = memberId;
        this.amount = amount;
        this.walletAmount = walletAmount;
        this.canceledAmount = canceledAmount;
        this.cancelingAmount = cancelingAmount;
        this.status = status;
    }

    public static Payment start(String paymentKey, String orderNo, long memberId, Money amount) {
        return start(paymentKey, orderNo, memberId, amount, Money.zero());
    }

    public static Payment start(
            String paymentKey, String orderNo, long memberId, Money amount, Money walletAmount) {
        Payment payment =
                new Payment(
                        null,
                        paymentKey,
                        orderNo,
                        memberId,
                        amount,
                        walletAmount,
                        Money.zero(),
                        Money.zero(),
                        PaymentStatus.READY);
        payment.changeTo(PaymentStatus.IN_PROGRESS, "START");
        return payment;
    }

    public void approve(String reason) {
        changeTo(PaymentStatus.DONE, reason);
    }

    public void fail(String reason) {
        changeTo(PaymentStatus.FAILED, reason);
    }

    public void markUnknown(String reason) {
        changeTo(PaymentStatus.UNKNOWN, reason);
    }

    public Money cancelableAmount() {
        return amount.minus(canceledAmount).minus(cancelingAmount);
    }

    /** PG에 물어보기 전에 금액을 먼저 잡아 둔다. */
    public void requestCancel(Money cancelAmount) {
        if (!status.canGoTo(PaymentStatus.CANCELED)) {
            throw new BusinessException(
                    ErrorCode.ILLEGAL_STATE_TRANSITION, status + " 상태의 결제는 취소할 수 없습니다");
        }
        boolean nothingToCancel = cancelAmount.equals(Money.zero()) && !amount.equals(Money.zero());
        if (nothingToCancel || !cancelableAmount().isGreaterThanOrEqual(cancelAmount)) {
            throw new BusinessException(ErrorCode.PAYMENT_CANCEL_EXCEEDED);
        }
        cancelingAmount = cancelingAmount.plus(cancelAmount);
    }

    public void completeCancel(Money cancelAmount) {
        cancelingAmount = cancelingAmount.minus(cancelAmount);
        canceledAmount = canceledAmount.plus(cancelAmount);
        changeTo(
                canceledAmount.equals(amount)
                        ? PaymentStatus.CANCELED
                        : PaymentStatus.PARTIAL_CANCELED,
                "CANCEL_DONE");
    }

    public void rejectCancel(Money cancelAmount) {
        cancelingAmount = cancelingAmount.minus(cancelAmount);
    }

    private void changeTo(PaymentStatus to, String reason) {
        if (!status.canGoTo(to)) {
            throw new BusinessException(
                    ErrorCode.ILLEGAL_STATE_TRANSITION,
                    "결제 상태를 " + status + "에서 " + to + "(으)로 바꿀 수 없습니다");
        }
        changes.add(new PaymentStatusChange(status.name(), to.name(), reason));
        status = to;
    }

    public Long id() {
        return id;
    }

    public String paymentKey() {
        return paymentKey;
    }

    public String orderNo() {
        return orderNo;
    }

    public long memberId() {
        return memberId;
    }

    public Money amount() {
        return amount;
    }

    public Money walletAmount() {
        return walletAmount;
    }

    public Money canceledAmount() {
        return canceledAmount;
    }

    public Money cancelingAmount() {
        return cancelingAmount;
    }

    public PaymentStatus status() {
        return status;
    }

    public List<PaymentStatusChange> changes() {
        return List.copyOf(changes);
    }
}
