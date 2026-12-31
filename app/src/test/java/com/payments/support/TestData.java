package com.payments.support;

import com.payments.common.Money;
import com.payments.member.MemberService;
import com.payments.member.auth.AuthService;
import com.payments.product.BookFixture;
import com.payments.product.ProductService;
import com.payments.wallet.application.WalletService;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** 통합 테스트에서 회원과 책을 한 줄로 만든다. */
@Component
public class TestData {

    private final MemberService members;
    private final ProductService products;
    private final AuthService auth;
    private final WalletService wallets;

    public TestData(
            MemberService members,
            ProductService products,
            AuthService auth,
            WalletService wallets) {
        this.members = members;
        this.products = products;
        this.auth = auth;
        this.wallets = wallets;
    }

    /** 핏머니 10만 원을 가진 회원. */
    public long member() {
        long id = newMember();
        wallets.charge(id, Money.of(100_000));
        return id;
    }

    /** 막 가입해서 핏머니가 없는 회원. */
    public long newMember() {
        return members.join(
                        new MemberService.JoinCommand(
                                UUID.randomUUID() + "@book.com", "password1!", "김책", 2))
                .id();
    }

    public AuthService.Tokens login() {
        String email = UUID.randomUUID() + "@book.com";
        long id = members.join(new MemberService.JoinCommand(email, "password1!", "김책", 2)).id();
        wallets.charge(id, Money.of(100_000));
        return auth.login(email, "password1!");
    }

    public void withdraw(long memberId) {
        members.withdraw(memberId);
    }

    /** 대여료 2,000원, 보증금 10,000원인 책을 count권 만든다. */
    public long book(int count) {
        long id = products.register(BookFixture.book()).id();
        if (count > 0) {
            products.stockIn(id, count);
        }
        return id;
    }

    public int available(long productId) {
        return products.get(productId).availableCount();
    }
}
