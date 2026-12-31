package com.payments.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.payment.application.PaymentService;
import com.payments.payment.domain.PaymentStatus;
import com.payments.support.AbstractServiceTest;
import com.payments.support.OtherServices;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class ApproveTest extends AbstractServiceTest {

    @Autowired ApprovePaymentService approve;
    @Autowired PaymentService payments;
    @Autowired JdbcClient jdbc;

    String key = "pk-" + UUID.randomUUID();
    String orderNo = "O-" + UUID.randomUUID();
    String order = "/internal/orders/" + orderNo;
    String wallet = "/internal/wallets/1";

    @BeforeEach
    void others() {
        OtherServices.reply(order + "/start-payment", 200, "{\"amount\": 6000}");
        OtherServices.reply(order + "/mark-paid", 200, "");
        OtherServices.reply(order + "/mark-payment-failed", 200, "");
        OtherServices.reply(wallet + "/use", 200, "");
        OtherServices.reply(wallet + "/refund", 200, "");
        OtherServices.reply("/v1/payments/confirm", 200, "{\"status\": \"DONE\"}");
    }

    List<String> events() {
        return jdbc.sql(
                        """
                        SELECT JSON_UNQUOTE(message->'$.type')
                        FROM payment_db.outbox
                        WHERE message LIKE ? OR message LIKE ?
                        ORDER BY id
                        """)
                .params("%" + key + "%", "%" + orderNo + "%")
                .query(String.class)
                .list();
    }

    void pay(long card) {
        approve.approve(
                new ApprovePaymentService.Command(
                        1L, key, orderNo, Money.of(card), Money.of(2000)));
    }

    @Test
    void 신청과_지갑과_PG를_차례로_부른다() {
        pay(4000);

        assertThat(payments.get(1L, key).status()).isEqualTo(PaymentStatus.DONE);
        assertThat(OtherServices.count(wallet + "/use")).isEqualTo(1);
        assertThat(events()).containsExactly("PaymentApproved");
    }

    @Test
    void 카드가_거절되면_핏머니를_돌려준다() {
        OtherServices.reply("/v1/payments/confirm", 403, "{\"code\": \"REJECT_CARD_COMPANY\"}");

        assertThatThrownBy(() -> pay(4000)).isInstanceOf(BusinessException.class);
        assertThat(events()).containsExactly("RefundRequested", "PaymentFailed");
    }

    @Test
    void 지갑이_답하지_않으면_뺐는지_몰라도_되돌려_달라고_한다() {
        OtherServices.slow(wallet + "/use", 4000);

        assertThatThrownBy(() -> pay(4000))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SERVICE_UNAVAILABLE);
        assertThat(events()).containsExactlyInAnyOrder("RefundRequested", "PaymentFailed");
    }

    @Test
    void 금액이_다르면_신청을_다시_결제할_수_있게_돌려놓는다() {
        assertThatThrownBy(() -> pay(1))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_AMOUNT_MISMATCH);

        assertThat(events()).containsExactly("PaymentFailed");
    }
}
