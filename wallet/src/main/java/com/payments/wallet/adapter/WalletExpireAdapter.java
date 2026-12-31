package com.payments.wallet.adapter;

import com.payments.wallet.application.WalletExpireRepository;
import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class WalletExpireAdapter implements WalletExpireRepository {

    private final JdbcClient jdbc;

    public WalletExpireAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int expireGiftCards(Instant now) {
        return jdbc.sql(
                        """
                        UPDATE wallet_db.gift_card
                        SET status = 'EXPIRED'
                        WHERE status = 'ISSUED' AND expires_at <= ?
                        """)
                .param(Timestamp.from(now))
                .update();
    }

    @Override
    public boolean isUnusedSince(long memberId, Instant cutoff) {
        return jdbc.sql(
                                """
                                SELECT COUNT(*)
                                FROM wallet_db.wallet_ledger
                                WHERE member_id = ? AND created_at >= ?
                                """)
                        .params(memberId, Timestamp.from(cutoff))
                        .query(Integer.class)
                        .single()
                == 0;
    }
}
