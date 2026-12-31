package com.payments.connect;

import com.payments.common.Money;
import com.payments.member.LoadWalletBalancePort;
import com.payments.wallet.application.WalletService;
import org.springframework.stereotype.Component;

@Component
class WalletModuleAdapter implements LoadWalletBalancePort {

    private final WalletService wallets;

    WalletModuleAdapter(WalletService wallets) {
        this.wallets = wallets;
    }

    @Override
    public Money balanceOf(long memberId) {
        return wallets.get(memberId).balance();
    }
}
