package com.payments.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import com.payments.support.FakePg;
import com.payments.support.TestData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@AutoConfigureMockMvc
class IdempotencyTest extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired TestData data;
    @Autowired ObjectMapper json;

    String token;
    String orderNo;
    String key = "pk-" + UUID.randomUUID();
    String idem = UUID.randomUUID().toString();

    @BeforeEach
    void order() throws Exception {
        token = data.login().accessToken();
        var res =
                send(
                        "/api/v1/orders",
                        UUID.randomUUID().toString(),
                        "{\"productIds\": [" + data.book(3) + "]}");
        orderNo = json.readTree(res.getContentAsString()).get("orderNo").asString();
    }

    MockHttpServletResponse send(String url, String idemKey, String body) throws Exception {
        var request =
                post(url)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body);
        if (idemKey != null) {
            request.header("Idempotency-Key", idemKey);
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    MockHttpServletResponse pay(String idemKey, long amount) throws Exception {
        return send(
                "/api/v1/payments/confirm",
                idemKey,
                "{\"paymentKey\": \"%s\", \"orderNo\": \"%s\", \"amount\": %d}"
                        .formatted(key, orderNo, amount));
    }

    @Test
    void 두_번_눌러도_같은_답을_받고_결제는_한_번만_된다() throws Exception {
        var first = pay(idem, 2000);
        var second = pay(idem, 2000);

        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(second.getContentAsString())
                .isEqualTo(first.getContentAsString())
                .contains("DONE");
        assertThat(FakePg.count("confirm", key)).isEqualTo(1);
    }

    @Test
    void 동시에_다섯_번_와도_PG는_한_번만_불린다() throws Exception {
        List<Integer> statuses = Collections.synchronizedList(new ArrayList<>());

        Concurrent.run(5, i -> statuses.add(pay(idem, 2000).getStatus()));

        assertThat(statuses).hasSize(5).contains(200).allMatch(s -> s == 200 || s == 409);
        assertThat(FakePg.count("confirm", key)).isEqualTo(1);
    }

    @Test
    void 실패도_그대로_다시_받는다() throws Exception {
        assertThat(pay(idem, 100).getStatus()).isEqualTo(400);
        assertThat(pay(idem, 100).getContentAsString()).contains("PAYMENT_AMOUNT_MISMATCH");
    }

    @Test
    void 같은_키로_다른_내용을_보내면_거절한다() throws Exception {
        pay(idem, 2000);

        assertThat(pay(idem, 1000).getStatus()).isEqualTo(422);
    }

    @Test
    void 키가_없으면_거절한다() throws Exception {
        assertThat(pay(null, 2000).getContentAsString()).contains("IDEMPOTENCY_KEY_REQUIRED");
    }
}
