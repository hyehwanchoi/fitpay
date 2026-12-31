package com.payments.connect;

import com.payments.common.Money;
import com.payments.config.web.ServiceClients;
import com.payments.member.ActiveOrderPort;
import com.payments.member.LoadWalletBalancePort;
import com.payments.member.MemberService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/** 탈퇴할 때 신청과 지갑 서비스에 물어본다. 신청 서비스의 질문에도 답한다. */
@RestController
class MemberConnect implements ActiveOrderPort, LoadWalletBalancePort {

    private final MemberService members;
    private final RestClient order;
    private final RestClient wallet;

    MemberConnect(
            @Lazy MemberService members,
            ServiceClients clients,
            @Value("${services.order}") String orderUrl,
            @Value("${services.wallet}") String walletUrl) {
        this.members = members;
        this.order = clients.to(orderUrl);
        this.wallet = clients.to(walletUrl);
    }

    @PostMapping("/internal/members/{id}/require-active")
    void requireActive(@PathVariable long id) {
        members.get(id).requireActive();
    }

    @Override
    public boolean hasActiveOrder(long memberId) {
        return order.get()
                .uri("/internal/members/{id}/has-active-order", memberId)
                .retrieve()
                .body(Boolean.class);
    }

    @Override
    public Money balanceOf(long memberId) {
        return wallet.get()
                .uri("/internal/wallets/{id}/balance", memberId)
                .retrieve()
                .body(Money.class);
    }
}
