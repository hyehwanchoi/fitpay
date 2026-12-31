package com.payments.wallet.application;

import com.payments.common.Money;
import com.payments.wallet.domain.Wallet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class DepositService {

    private static final Logger log = LoggerFactory.getLogger(DepositService.class);

    private final WalletRepository wallets;
    private final HoldRepository holds;

    public DepositService(WalletRepository wallets, HoldRepository holds) {
        this.wallets = wallets;
        this.holds = holds;
    }

    /** 이미 묶여 있으면 아무 일도 하지 않는다. 카드를 바꿔 다시 결제할 때 두 번 묶이지 않는다. */
    public void hold(long memberId, long orderLineId, Money amount) {
        Wallet wallet = wallets.findForUpdate(memberId);
        if (holds.find(orderLineId).isPresent()) {
            return;
        }
        wallet.hold(txId(orderLineId), amount);
        holds.insert(new HoldRepository.Hold(orderLineId, memberId, amount));
        wallets.save(wallet);
        logEvent("deposit.held", orderLineId, amount);
    }

    /** 보증금을 정리한다. 묶은 적이 없거나 이미 정리했으면 아무 일도 하지 않는다. */
    public void settle(long orderLineId, Money forfeit) {
        var hold = holds.find(orderLineId).orElse(null);
        if (hold == null) {
            return;
        }
        Wallet wallet = wallets.findForUpdate(hold.memberId());
        if (!holds.settle(orderLineId, forfeit)) {
            return;
        }
        wallet.settleHold(txId(orderLineId), hold.amount(), forfeit);
        wallets.save(wallet);
        logEvent(
                forfeit.equals(Money.zero()) ? "deposit.released" : "deposit.forfeited",
                orderLineId,
                forfeit);
    }

    private static String txId(long orderLineId) {
        return "HOLD-" + orderLineId;
    }

    private static void logEvent(String action, long orderLineId, Money amount) {
        log.atInfo()
                .addKeyValue("event.action", action)
                .addKeyValue("orderLineId", orderLineId)
                .addKeyValue("accent.amount", amount.amount())
                .log(action);
    }
}
