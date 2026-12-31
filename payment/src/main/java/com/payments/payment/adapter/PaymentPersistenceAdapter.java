package com.payments.payment.adapter;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.payment.application.PaymentRepository;
import com.payments.payment.domain.Payment;
import com.payments.payment.domain.PaymentCancel;
import com.payments.payment.domain.PaymentStatus;
import com.payments.payment.domain.PaymentStatusChange;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentPersistenceAdapter implements PaymentRepository {

    private final JdbcClient jdbc;

    public PaymentPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insert(Payment p) {
        try {
            jdbc.sql(
                            """
                            INSERT INTO payment_db.payment (payment_key, order_no, member_id, amount, wallet_amount,
                                status)
                            VALUES (?, ?, ?, ?, ?, ?)
                            """)
                    .params(
                            p.paymentKey(),
                            p.orderNo(),
                            p.memberId(),
                            p.amount().amount(),
                            p.walletAmount().amount(),
                            p.status().name())
                    .update();
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_EXISTS);
        }
        saveHistory(p);
    }

    @Override
    public void update(Payment p) {
        jdbc.sql(
                        """
                        UPDATE payment_db.payment
                        SET status = ?, canceled_amount = ?, canceling_amount = ?
                        WHERE payment_key = ?
                        """)
                .params(
                        p.status().name(),
                        p.canceledAmount().amount(),
                        p.cancelingAmount().amount(),
                        p.paymentKey())
                .update();
        saveHistory(p);
    }

    @Override
    public Optional<Payment> find(String paymentKey) {
        return jdbc.sql("SELECT * FROM payment_db.payment WHERE payment_key = ?")
                .param(paymentKey)
                .query(PaymentPersistenceAdapter::toPayment)
                .optional();
    }

    @Override
    public Optional<Payment> findForUpdate(String paymentKey) {
        return jdbc.sql("SELECT * FROM payment_db.payment WHERE payment_key = ? FOR UPDATE")
                .param(paymentKey)
                .query(PaymentPersistenceAdapter::toPayment)
                .optional();
    }

    @Override
    public void insertCancel(PaymentCancel c) {
        jdbc.sql(
                        """
                        INSERT INTO payment_db.payment_cancel (cancel_key, payment_key, amount, reason, status)
                        VALUES (?, ?, ?, ?, 'REQUESTED')
                        """)
                .params(c.cancelKey(), c.paymentKey(), c.amount().amount(), c.reason())
                .update();
    }

    @Override
    public boolean finishCancel(String cancelKey, boolean done) {
        return jdbc.sql(
                                """
                                UPDATE payment_db.payment_cancel
                                SET status = ?
                                WHERE cancel_key = ? AND status = 'REQUESTED'
                                """)
                        .params(done ? "DONE" : "REJECTED", cancelKey)
                        .update()
                == 1;
    }

    @Override
    public List<Payment> findUnresolved(Instant before, int limit) {
        return jdbc.sql(
                        """
                        SELECT *
                        FROM payment_db.payment
                        WHERE status IN ('UNKNOWN', 'IN_PROGRESS') AND updated_at < ?
                        ORDER BY updated_at LIMIT ?
                        """)
                .params(Timestamp.from(before), limit)
                .query(PaymentPersistenceAdapter::toPayment)
                .list();
    }

    @Override
    public List<PaymentCancel> findUnresolvedCancels(Instant before, int limit) {
        return jdbc.sql(
                        """
                        SELECT *
                        FROM payment_db.payment_cancel
                        WHERE status = 'REQUESTED' AND created_at < ?
                        ORDER BY created_at LIMIT ?
                        """)
                .params(Timestamp.from(before), limit)
                .query(
                        (rs, row) ->
                                new PaymentCancel(
                                        rs.getString("cancel_key"),
                                        rs.getString("payment_key"),
                                        Money.of(rs.getLong("amount")),
                                        rs.getString("reason")))
                .list();
    }

    @Override
    public void insertRecovery(String paymentKey, Money amount, String reason) {
        jdbc.sql(
                        """
                        INSERT INTO payment_db.payment_recovery (payment_key, amount, reason)
                        VALUES (?, ?, ?)
                        """)
                .params(paymentKey, amount.amount(), reason)
                .update();
    }

    private void saveHistory(Payment p) {
        String memberId = MDC.get("memberId");
        for (PaymentStatusChange c : p.changes()) {
            jdbc.sql(
                            """
                            INSERT INTO payment_db.payment_status_history (payment_key, from_status, to_status, reason,
                                actor, trace_id)
                            VALUES (?, ?, ?, ?, ?, ?)
                            """)
                    .params(
                            Arrays.asList(
                                    p.paymentKey(),
                                    c.from(),
                                    c.to(),
                                    c.reason(),
                                    memberId == null ? "SYSTEM" : "MEMBER:" + memberId,
                                    MDC.get("traceId")))
                    .update();
        }
    }

    private static Payment toPayment(ResultSet rs, int row) throws SQLException {
        return new Payment(
                rs.getLong("id"),
                rs.getString("payment_key"),
                rs.getString("order_no"),
                rs.getLong("member_id"),
                Money.of(rs.getLong("amount")),
                Money.of(rs.getLong("wallet_amount")),
                Money.of(rs.getLong("canceled_amount")),
                Money.of(rs.getLong("canceling_amount")),
                PaymentStatus.valueOf(rs.getString("status")));
    }
}
