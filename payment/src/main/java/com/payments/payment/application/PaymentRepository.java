package com.payments.payment.application;

import com.payments.common.Money;
import com.payments.payment.domain.Payment;
import com.payments.payment.domain.PaymentCancel;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository {

    /** 같은 결제나 같은 신청의 살아 있는 결제가 있으면 예외. */
    void insert(Payment payment);

    void update(Payment payment);

    Optional<Payment> find(String paymentKey);

    /** 읽으면서 잠근다. 트랜잭션이 끝날 때까지 다른 요청은 기다린다. */
    Optional<Payment> findForUpdate(String paymentKey);

    /** before보다 먼저 멈춘 결제들. UNKNOWN과, 처리 중에 서버가 꺼진 IN_PROGRESS. */
    List<Payment> findUnresolved(Instant before, int limit);

    /** before보다 먼저 요청했는데 아직 답을 모르는 취소들. */
    List<PaymentCancel> findUnresolvedCancels(Instant before, int limit);

    /** 사람이 확인할 목록에 올린다. */
    void insertRecovery(String paymentKey, Money amount, String reason);

    void insertCancel(PaymentCancel cancel);

    /** REQUESTED인 취소만 바꾼다. 이미 끝난 취소면 false. */
    boolean finishCancel(String cancelKey, boolean done);
}
