package com.payments.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.order.domain.OrderStatus;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.FakePg;
import com.payments.support.TestData;
import com.payments.wallet.application.WalletReconciliationRepository.BrokenWallet;
import com.payments.wallet.application.WalletReconciliationService;
import com.payments.wallet.application.WalletService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class AdminActionTest extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired WalletService wallets;
    @Autowired WalletReconciliationService reconciliation;
    @Autowired OrderService orders;
    @Autowired ApprovePaymentService approve;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;

    int call(String role, String url, String body) throws Exception {
        var admin =
                jwt().jwt(j -> j.subject("777").claim("role", role))
                        .authorities(new SimpleGrantedAuthority("ROLE_" + role));
        return mvc.perform(
                        post("/api/v1/admin" + url)
                                .with(admin)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    List<String> audits(String target) {
        return jdbc.sql(
                        """
                        SELECT CONCAT(admin_id, ' ', action, ' ', reason)
                        FROM payment_db.admin_audit_log
                        WHERE target = ?
                        """)
                .param(target)
                .query(String.class)
                .list();
    }

    @Test
    void 잔액을_고치면_원장과_감사_기록이_함께_남는다() throws Exception {
        long member = data.member();

        assertThat(
                        call(
                                "ADMIN",
                                "/wallets/" + member + "/adjustments",
                                "{\"amount\": 5000, \"reason\": \"이중 차감 보상\"}"))
                .isEqualTo(200);

        assertThat(wallets.get(member).balance()).isEqualTo(Money.of(105_000));
        assertThat(reconciliation.findBroken())
                .extracting(BrokenWallet::memberId)
                .doesNotContain(member);
        assertThat(audits("wallet:" + member)).containsExactly("777 WALLET_ADJUST 이중 차감 보상");
    }

    @Test
    void 사유가_없거나_관리자가_아니면_아무_일도_안_일어난다() throws Exception {
        long member = data.member();

        assertThat(call("ADMIN", "/wallets/" + member + "/adjustments", "{\"amount\": 5000}"))
                .isEqualTo(400);
        assertThat(
                        call(
                                "BUYER",
                                "/wallets/" + member + "/adjustments",
                                "{\"amount\": 5000, \"reason\": \"x\"}"))
                .isEqualTo(403);

        assertThat(wallets.get(member).balance()).isEqualTo(Money.of(100_000));
        assertThat(audits("wallet:" + member)).isEmpty();
    }

    @Test
    void 처리가_실패하면_기록도_남지_않는다() throws Exception {
        long member = data.member();

        assertThat(
                        call(
                                "ADMIN",
                                "/wallets/" + member + "/adjustments",
                                "{\"amount\": -200000, \"reason\": \"잘못 입력\"}"))
                .isEqualTo(409);

        assertThat(audits("wallet:" + member)).isEmpty();
    }

    @Test
    void 결과를_모르는_결제는_PG에_물어본_대로만_확정한다() throws Exception {
        long member = data.member();
        String key = "pk-" + UUID.randomUUID();
        String orderNo = orders.create(member, List.of(data.book(1))).orderNo();
        FakePg.slow("confirm");
        approve.approve(new ApprovePaymentService.Command(member, key, orderNo, Money.of(2000)));
        FakePg.reply(key, 200, "{\"status\": \"DONE\"}");

        assertThat(call("ADMIN", "/payments/" + key + "/confirm", "{\"reason\": \"고객 문의\"}"))
                .isEqualTo(200);

        assertThat(orders.get(member, orderNo).status()).isEqualTo(OrderStatus.PAID);
        assertThat(audits("payment:" + key)).hasSize(1);
    }
}
