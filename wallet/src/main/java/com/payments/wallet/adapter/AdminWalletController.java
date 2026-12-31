package com.payments.wallet.adapter;

import com.payments.common.AdminAudit;
import com.payments.common.CurrentMember;
import com.payments.common.MemberPrincipal;
import com.payments.wallet.application.WalletService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AdminWalletController {

    private final WalletService wallets;
    private final AdminAudit audit;

    AdminWalletController(WalletService wallets, AdminAudit audit) {
        this.wallets = wallets;
        this.audit = audit;
    }

    @PostMapping("/api/v1/admin/wallets/{memberId}/adjustments")
    void adjust(
            @CurrentMember MemberPrincipal admin,
            @PathVariable long memberId,
            @Valid @RequestBody AdjustRequest r) {
        var action =
                new AdminAudit.Action(
                        admin.memberId(), "WALLET_ADJUST", "wallet:" + memberId, r.reason());
        audit.run(
                action,
                () -> Map.of("balance", wallets.get(memberId).balance().amount()),
                () -> wallets.adjust(memberId, r.amount()));
    }

    record AdjustRequest(long amount, @NotBlank @Size(max = 200) String reason) {}
}
