package com.payments.connect;

import com.payments.common.Money;
import com.payments.payment.application.WalletPort;
import com.payments.wallet.application.WalletService;
import org.springframework.stereotype.Component;

@Component
class PaymentWalletModuleAdapter implements WalletPort {

    private final WalletService wallets;

    PaymentWalletModuleAdapter(WalletService wallets) {
        this.wallets = wallets;
    }

    @Override
    public void use(long memberId, String paymentKey, Money amount) {
        wallets.use(memberId, "USE-" + paymentKey, amount);
    }

    @Override
    public void refund(long memberId, String paymentKey, Money amount) {
        wallets.refund(memberId, "REFUND-" + paymentKey, amount, "USE-" + paymentKey);
    }
}
