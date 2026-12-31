package com.payments.wallet.adapter;

import com.payments.common.Money;
import com.payments.wallet.application.HoldRepository;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class HoldPersistenceAdapter implements HoldRepository {

    private final JdbcClient jdbc;

    public HoldPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Hold> find(long orderLineId) {
        return jdbc.sql("SELECT * FROM wallet_db.wallet_hold WHERE order_line_id = ?")
                .param(orderLineId)
                .query(
                        (rs, row) ->
                                new Hold(
                                        orderLineId,
                                        rs.getLong("member_id"),
                                        Money.of(rs.getLong("amount"))))
                .optional();
    }

    @Override
    public void insert(Hold h) {
        jdbc.sql(
                        """
                        INSERT INTO wallet_db.wallet_hold (order_line_id, member_id, amount, status)
                        VALUES (?, ?, ?, 'HELD')
                        """)
                .params(h.orderLineId(), h.memberId(), h.amount().amount())
                .update();
    }

    @Override
    public boolean settle(long orderLineId, Money forfeited) {
        return jdbc.sql(
                                """
                                UPDATE wallet_db.wallet_hold
                                SET status = 'SETTLED', forfeited = ?
                                WHERE order_line_id = ? AND status = 'HELD'
                                """)
                        .params(forfeited.amount(), orderLineId)
                        .update()
                == 1;
    }
}
