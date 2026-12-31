package com.payments.order.adapter;

import com.payments.common.Money;
import com.payments.order.application.LateFeeRepository;
import java.time.LocalDate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class LateFeePersistenceAdapter implements LateFeeRepository {

    private final JdbcClient jdbc;

    public LateFeePersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Money total(long lineId) {
        return Money.of(
                jdbc.sql(
                                """
                                SELECT COALESCE(SUM(amount), 0)
                                FROM order_db.late_fee
                                WHERE order_line_id = ?
                                """)
                        .param(lineId)
                        .query(Long.class)
                        .single());
    }

    @Override
    public void accrue(long lineId, LocalDate date, Money amount) {
        jdbc.sql(
                        """
                        INSERT IGNORE INTO order_db.late_fee (order_line_id, source, amount)
                        VALUES (?, ?, ?)
                        """)
                .params(lineId, "DAY-" + date, amount.amount())
                .update();
    }

    @Override
    public void waive(long lineId, String waiveId, Money amount, String reason) {
        jdbc.sql(
                        """
                        INSERT INTO order_db.late_fee (order_line_id, source, amount, reason)
                        VALUES (?, ?, ?, ?)
                        """)
                .params(lineId, "WAIVE-" + waiveId, -amount.amount(), reason)
                .update();
    }
}
