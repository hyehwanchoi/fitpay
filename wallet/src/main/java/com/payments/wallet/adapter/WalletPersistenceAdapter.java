package com.payments.wallet.adapter;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.wallet.application.WalletRepository;
import com.payments.wallet.domain.LedgerEntry;
import com.payments.wallet.domain.Wallet;
import java.util.Arrays;
import java.util.Optional;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class WalletPersistenceAdapter implements WalletRepository {

    private final JdbcClient jdbc;

    public WalletPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Wallet find(long memberId) {
        return select(memberId, "").orElseGet(() -> Wallet.open(memberId));
    }

    @Override
    public Wallet findForUpdate(long memberId) {
        if (select(memberId, "").isEmpty()) {
            jdbc.sql(
                            """
                            INSERT INTO wallet_db.wallet (member_id)
                            VALUES (?)
                            ON DUPLICATE KEY UPDATE member_id = member_id
                            """)
                    .param(memberId)
                    .update();
        }
        return select(memberId, " FOR UPDATE").orElseThrow();
    }

    private Optional<Wallet> select(long memberId, String lock) {
        return jdbc.sql("SELECT * FROM wallet_db.wallet WHERE member_id = ?" + lock)
                .param(memberId)
                .query(
                        (rs, row) ->
                                new Wallet(
                                        memberId,
                                        Money.of(rs.getLong("balance")),
                                        Money.of(rs.getLong("held"))))
                .optional();
    }

    @Override
    public boolean hasLedger(String txId) {
        return jdbc.sql("SELECT COUNT(*) FROM wallet_db.wallet_ledger WHERE tx_id = ?")
                        .param(txId)
                        .query(Integer.class)
                        .single()
                > 0;
    }

    @Override
    public void save(Wallet w) {
        jdbc.sql(
                        """
                        INSERT INTO wallet_db.wallet (member_id, balance, held)
                        VALUES (:id, :balance, :held)
                        ON DUPLICATE KEY UPDATE balance = :balance, held = :held
                        """)
                .param("id", w.memberId())
                .param("balance", w.balance().amount())
                .param("held", w.held().amount())
                .update();
        w.entries().forEach(e -> append(w.memberId(), e));
    }

    private void append(long memberId, LedgerEntry e) {
        try {
            jdbc.sql(
                            """
                            INSERT INTO wallet_db.wallet_ledger (member_id, tx_id, type, amount, balance_after,
                                original_tx_id, trace_id)
                            VALUES (?, ?, ?, ?, ?, ?, ?)
                            """)
                    .params(
                            Arrays.asList(
                                    memberId,
                                    e.txId(),
                                    e.type().name(),
                                    e.amount().amount(),
                                    e.balanceAfter().amount(),
                                    e.originalTxId(),
                                    MDC.get("traceId")))
                    .update();
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.WALLET_DUPLICATED_TX);
        }
    }
}
