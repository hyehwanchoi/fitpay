package com.payments.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.order.domain.Order;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.payment.application.CancelPaymentService;
import com.payments.payment.domain.Payment;
import com.payments.payment.domain.PaymentStatus;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.FakePg;
import com.payments.support.LogCapture;
import com.payments.support.TestData;
import com.payments.wallet.application.WalletService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MixedPaymentTest extends AbstractIntegrationTest {

    @Autowired ApprovePaymentService approve;
    @Autowired CancelPaymentService cancel;
    @Autowired OrderService orders;
    @Autowired WalletService wallets;
    @Autowired TestData data;

    long member;
    String key = "pk-" + UUID.randomUUID();
    Money before;

    @BeforeEach
    void charge() {
        member = data.member();
        wallets.charge(member, Money.of(5_000));
        before = wallets.get(member).balance();
    }

    Payment pay(long card, long wallet) {
        Order order = orders.create(member, List.of(data.book(1)));
        return approve.approve(
                new ApprovePaymentService.Command(
                        member, key, order.orderNo(), Money.of(card), Money.of(wallet)));
    }

    @Test
    void 핏머니와_카드로_나눠_낸다() {
        assertThat(pay(1500, 500).status()).isEqualTo(PaymentStatus.DONE);
        assertThat(wallets.get(member).balance()).isEqualTo(before.minus(Money.of(500)));
    }

    @Test
    void 카드가_거절되면_핏머니도_돌아온다() {
        FakePg.reply("confirm", 403, "{\"code\": \"REJECT_CARD_PAYMENT\"}");

        try (var logs = new LogCapture()) {
            assertThatThrownBy(() -> pay(1500, 500))
                    .extracting("errorCode")
                    .isEqualTo(ErrorCode.PAYMENT_REJECTED);

            assertThat(wallets.get(member).balance()).isEqualTo(before);
            assertThat(logs.events("wallet.refunded"))
                    .singleElement()
                    .satisfies(e -> assertThat(e).containsEntry("originalTxId", "USE-" + key));
        }
    }

    @Test
    void 핏머니만으로_내면_PG를_부르지_않는다() {
        assertThat(pay(0, 2000).status()).isEqualTo(PaymentStatus.DONE);
        assertThat(FakePg.count("confirm", key)).isZero();

        assertThat(cancel.cancelAll(member, key, "단순 변심").status())
                .isEqualTo(PaymentStatus.CANCELED);
        assertThat(wallets.get(member).balance()).isEqualTo(before);
    }

    @Test
    void 잔액이_모자라면_카드도_긁지_않는다() {
        wallets.use(member, "USE-ALL-" + key, wallets.get(member).available());

        assertThatThrownBy(() -> pay(1500, 500))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.WALLET_INSUFFICIENT_BALANCE);
        assertThat(FakePg.count("confirm", key)).isZero();
    }

    @Test
    void 핏머니가_남아_있으면_탈퇴할_수_없다() {
        assertThatThrownBy(() -> data.withdraw(member))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MEMBER_HAS_BALANCE);
    }
}
