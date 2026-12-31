package com.payments.wallet.adapter;

import com.payments.common.Money;
import com.payments.wallet.application.GiftCardRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class GiftCardPersistenceAdapter implements GiftCardRepository {

    private final JdbcClient jdbc;

    public GiftCardPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void issue(String code, Money amount, Instant expiresAt) {
        jdbc.sql(
                        """
                        INSERT INTO wallet_db.gift_card (code, amount, status, expires_at)
                        VALUES (?, ?, 'ISSUED', ?)
                        """)
                .params(code, amount.amount(), Timestamp.from(expiresAt))
                .update();
    }

    @Override
    public Optional<Money> redeem(String code, long memberId, Instant now) {
        int changed =
                jdbc.sql(
                                """
                                UPDATE wallet_db.gift_card
                                SET status = 'REDEEMED', redeemed_by = ?
                                WHERE code = ? AND status = 'ISSUED' AND expires_at > ?
                                """)
                        .params(memberId, code, Timestamp.from(now))
                        .update();
        if (changed == 0) {
            return Optional.empty();
        }
        return jdbc.sql("SELECT amount FROM wallet_db.gift_card WHERE code = ?")
                .param(code)
                .query(Long.class)
                .optional()
                .map(Money::of);
    }
}
