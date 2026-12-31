package com.payments.connect;

import com.payments.common.Money;
import com.payments.wallet.application.DepositService;
import com.payments.wallet.application.WalletService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 결제, 신청, 회원 서비스가 부른다. */
@RestController
@RequestMapping("/internal")
class InternalWalletController {

    private final WalletService wallets;
    private final DepositService deposits;

    InternalWalletController(WalletService wallets, DepositService deposits) {
        this.wallets = wallets;
        this.deposits = deposits;
    }

    @GetMapping("/wallets/{memberId}/balance")
    Money balance(@PathVariable long memberId) {
        return wallets.get(memberId).balance();
    }

    @PostMapping("/wallets/{memberId}/use")
    void use(
            @PathVariable long memberId,
            @RequestParam String paymentKey,
            @RequestParam long amount) {
        wallets.use(memberId, "USE-" + paymentKey, Money.of(amount));
    }

    @PostMapping("/deposits/{lineId}/hold")
    void hold(@PathVariable long lineId, @RequestParam long memberId, @RequestParam long amount) {
        deposits.hold(memberId, lineId, Money.of(amount));
    }

    @PostMapping("/deposits/{lineId}/settle")
    void settle(@PathVariable long lineId, @RequestParam long forfeit) {
        deposits.settle(lineId, Money.of(forfeit));
    }
}
