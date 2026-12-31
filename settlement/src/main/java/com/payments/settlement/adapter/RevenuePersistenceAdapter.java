package com.payments.settlement.adapter;

import com.payments.settlement.application.RevenueRepository;
import com.payments.settlement.domain.RevenueTransaction;
import java.sql.Timestamp;
import java.time.LocalDate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class RevenuePersistenceAdapter implements RevenueRepository {

    private final JdbcClient jdbc;

    public RevenuePersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(RevenueTransaction t, LocalDate closingDate) {
        jdbc.sql(
                        """
                        INSERT IGNORE INTO settlement_db.revenue_transaction (source_tx_id, order_line_id, type,
                            amount, occurred_at, closing_date)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """)
                .params(
                        t.sourceTxId(),
                        t.orderLineId(),
                        t.type().name(),
                        t.amount().amount(),
                        Timestamp.from(t.occurredAt()),
                        closingDate)
                .update();
    }
}
