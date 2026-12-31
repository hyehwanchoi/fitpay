package com.payments.wallet.application;

import com.payments.common.Money;
import com.payments.wallet.domain.LedgerEntry;
import com.payments.wallet.domain.Wallet;
import com.payments.wallet.domain.WalletPolicy;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class WalletService {

    private static final Logger log = LoggerFactory.getLogger(WalletService.class);

    private final WalletRepository wallets;

    public WalletService(WalletRepository wallets) {
        this.wallets = wallets;
    }

    public Wallet charge(long memberId, Money amount) {
        return change(
                memberId,
                "wallet.charged",
                w -> w.charge("CHARGE-" + UUID.randomUUID(), amount, WalletPolicy.DEFAULT));
    }

    public Wallet addGiftCard(long memberId, String code, Money amount) {
        return change(memberId, "wallet.gift_card", w -> w.addGiftCard("GIFT-" + code, amount));
    }

    public Wallet use(long memberId, String txId, Money amount) {
        return change(memberId, "wallet.used", w -> w.use(txId, amount));
    }

    /** 결제가 실패했다. 빠졌으면 돌려주고, 아직 안 빠졌으면 나중에 못 빠지게 막는다. */
    public void undoUse(long memberId, String paymentKey, Money amount) {
        Wallet wallet = wallets.findForUpdate(memberId);
        String use = "USE-" + paymentKey;
        String refund = "REFUND-" + paymentKey;
        if (wallets.hasLedger(refund) || wallets.hasLedger("BLOCK-" + paymentKey)) {
            return;
        }
        boolean used = wallets.hasLedger(use);
        if (used) {
            wallet.refund(refund, amount, use);
        } else {
            wallet.block(use);
            wallet.block("BLOCK-" + paymentKey);
        }
        wallets.save(wallet);
        log.atWarn()
                .addKeyValue("event.action", "saga.compensated")
                .addKeyValue("paymentKey", paymentKey)
                .addKeyValue("used", used)
                .log("saga.compensated");
    }

    public Wallet refund(long memberId, String txId, Money amount, String originalTxId) {
        return change(memberId, "wallet.refunded", w -> w.refund(txId, amount, originalTxId));
    }

    public Wallet adjust(long memberId, long difference) {
        return change(
                memberId,
                "wallet.adjusted",
                w -> w.adjust("ADJUST-" + UUID.randomUUID(), difference));
    }

    @Transactional(readOnly = true)
    public Wallet get(long memberId) {
        return wallets.find(memberId);
    }

    private Wallet change(long memberId, String action, Consumer<Wallet> work) {
        Wallet wallet = wallets.findForUpdate(memberId);
        work.accept(wallet);
        wallets.save(wallet);
        LedgerEntry last = wallet.entries().getLast();
        log.atInfo()
                .addKeyValue("event.action", action)
                .addKeyValue("txId", last.txId())
                .addKeyValue("originalTxId", last.originalTxId())
                .addKeyValue("accent.amount", last.amount().amount())
                .log(action);
        return wallet;
    }
}
