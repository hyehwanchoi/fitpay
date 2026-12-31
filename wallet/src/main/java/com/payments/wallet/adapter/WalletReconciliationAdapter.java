package com.payments.wallet.adapter;

import com.payments.wallet.application.WalletReconciliationRepository;
import com.payments.wallet.domain.LedgerType;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class WalletReconciliationAdapter implements WalletReconciliationRepository {

    // 잔액을 늘리는 종류는 더하고, 줄이는 종류는 빼고, 보증금 묶기와 풀기는 0으로 본다.
    private static final String SIGN =
            Arrays.stream(LedgerType.values())
                    .map(t -> "WHEN '" + t.name() + "' THEN " + t.sign())
                    .collect(Collectors.joining(" ", "CASE l.type ", " END"));

    private final JdbcClient jdbc;

    public WalletReconciliationAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<BrokenWallet> findBrokenHolds() {
        return jdbc.sql(
                        """
                        SELECT w.member_id, w.held AS balance, COALESCE(SUM(h.amount), 0) AS ledger_sum
                        FROM wallet_db.wallet w
                        LEFT JOIN wallet_db.wallet_hold h ON h.member_id = w.member_id AND h.status = 'HELD'
                        GROUP BY w.member_id, w.held
                        HAVING w.held <> ledger_sum
                        """)
                .query(BrokenWallet.class)
                .list();
    }

    @Override
    public List<BrokenWallet> findBroken() {
        return jdbc.sql(
                        """
                        SELECT w.member_id, w.balance, COALESCE(SUM(l.amount * %s), 0) AS ledger_sum
                        FROM wallet_db.wallet w LEFT JOIN wallet_db.wallet_ledger l ON l.member_id = w.member_id
                        GROUP BY w.member_id, w.balance
                        HAVING w.balance <> ledger_sum
                        """
                                .formatted(SIGN))
                .query(BrokenWallet.class)
                .list();
    }
}
