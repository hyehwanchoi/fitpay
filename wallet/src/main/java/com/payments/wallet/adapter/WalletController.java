package com.payments.wallet.adapter;

import com.payments.common.CurrentMember;
import com.payments.common.Idempotent;
import com.payments.common.MemberPrincipal;
import com.payments.common.Money;
import com.payments.wallet.application.GiftCardService;
import com.payments.wallet.application.WalletService;
import com.payments.wallet.domain.Wallet;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wallets/me")
class WalletController {

    private final WalletService service;
    private final GiftCardService giftCards;

    WalletController(WalletService service, GiftCardService giftCards) {
        this.giftCards = giftCards;
        this.service = service;
    }

    @GetMapping
    WalletResponse get(@CurrentMember MemberPrincipal me) {
        return WalletResponse.from(service.get(me.memberId()));
    }

    @Idempotent
    @PostMapping("/charges")
    WalletResponse charge(@CurrentMember MemberPrincipal me, @Valid @RequestBody ChargeRequest r) {
        return WalletResponse.from(service.charge(me.memberId(), Money.of(r.amount())));
    }

    @Idempotent
    @PostMapping("/gift-cards")
    WalletResponse redeem(@CurrentMember MemberPrincipal me, @Valid @RequestBody RedeemRequest r) {
        return WalletResponse.from(giftCards.redeem(me.memberId(), r.code()));
    }

    record RedeemRequest(@NotBlank String code) {}

    record ChargeRequest(@Positive long amount) {}

    record WalletResponse(long balance, long available, long held) {
        static WalletResponse from(Wallet w) {
            return new WalletResponse(
                    w.balance().amount(), w.available().amount(), w.held().amount());
        }
    }
}
