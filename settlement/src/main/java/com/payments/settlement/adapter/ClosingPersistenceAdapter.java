package com.payments.settlement.adapter;

import com.payments.settlement.application.ClosingRepository;
import com.payments.settlement.domain.DailyRevenue;
import com.payments.settlement.domain.RevenueType;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ClosingPersistenceAdapter implements ClosingRepository {

    private final JdbcClient jdbc;

    public ClosingPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void reset(LocalDate date) {
        jdbc.sql(
                        """
                        DELETE
                        FROM settlement_db.daily_revenue
                        WHERE closing_date = ? AND status = 'DRAFT'
                        """)
                .param(date)
                .update();
        for (RevenueType type : RevenueType.values()) {
            jdbc.sql("INSERT INTO settlement_db.daily_revenue (closing_date, type) VALUES (?, ?)")
                    .params(date, type.name())
                    .update();
        }
    }

    @Override
    public void add(LocalDate date, List<Sum> sums) {
        String rows = String.join(", ", Collections.nCopies(sums.size(), "(?, ?, ?, ?)"));
        List<Object> values =
                sums.stream()
                        .flatMap(
                                s ->
                                        Stream.<Object>of(
                                                date, s.type().name(), s.count(), s.amount()))
                        .toList();
        jdbc.sql(
                        """
                        INSERT INTO settlement_db.daily_revenue (closing_date, type, tx_count, amount) VALUES %s AS new
                        ON DUPLICATE KEY UPDATE tx_count = daily_revenue.tx_count + new.tx_count, amount = daily_revenue.amount + new.amount
                        """
                                .formatted(rows))
                .params(values)
                .update();
    }

    @Override
    public void saveVat(DailyRevenue r) {
        jdbc.sql(
                        """
                        UPDATE settlement_db.daily_revenue
                        SET supply = ?, vat = ?
                        WHERE closing_date = ? AND type = ?
                        """)
                .params(r.supply(), r.vat(), r.closingDate(), r.type().name())
                .update();
    }

    @Override
    public boolean isConfirmed(LocalDate date) {
        return jdbc.sql(
                                """
                                SELECT COUNT(*)
                                FROM settlement_db.daily_revenue
                                WHERE closing_date = ? AND status = 'CONFIRMED'
                                """)
                        .param(date)
                        .query(Integer.class)
                        .single()
                > 0;
    }

    @Override
    public boolean confirm(LocalDate date) {
        return jdbc.sql(
                                """
                                UPDATE settlement_db.daily_revenue d
                                JOIN (SELECT SUM(tx_count) AS closed FROM settlement_db.daily_revenue WHERE closing_date = :date) s
                                SET d.status = 'CONFIRMED'
                                WHERE d.closing_date = :date AND d.status = 'DRAFT'
                                  AND s.closed = (SELECT COUNT(*) FROM settlement_db.revenue_transaction WHERE closing_date = :date)
                                """)
                        .param("date", date)
                        .update()
                > 0;
    }

    @Override
    public List<DailyRevenue> find(LocalDate date) {
        return jdbc.sql(
                        "SELECT * FROM settlement_db.daily_revenue WHERE closing_date = ? ORDER BY"
                                + " id")
                .param(date)
                .query(
                        (rs, row) ->
                                new DailyRevenue(
                                        date,
                                        RevenueType.valueOf(rs.getString("type")),
                                        rs.getLong("tx_count"),
                                        rs.getLong("amount"),
                                        rs.getLong("supply"),
                                        rs.getLong("vat"),
                                        rs.getString("status")))
                .list();
    }
}
