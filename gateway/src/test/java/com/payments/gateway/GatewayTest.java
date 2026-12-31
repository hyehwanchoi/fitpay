package com.payments.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.support.OtherServices;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class GatewayTest {

    @LocalServerPort int port;

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        for (String name :
                List.of(
                        "MEMBER_URL",
                        "PRODUCT_URL",
                        "ORDER_URL",
                        "PAYMENT_URL",
                        "WALLET_URL",
                        "SETTLEMENT_URL")) {
            registry.add(name, OtherServices::baseUrl);
        }
    }

    int status(String path) {
        return RestClient.create("http://localhost:" + port)
                .get()
                .uri(path)
                .exchange((req, res) -> res.getStatusCode().value());
    }

    @BeforeEach
    void backend() {
        OtherServices.reset();
        for (String path :
                List.of(
                        "/api/v1/orders/1",
                        "/api/v1/admin/order-lines/1",
                        "/internal/wallets/1/balance")) {
            OtherServices.reply(path, 200, "{}");
        }
    }

    @Test
    void 고객용_주소는_통과한다() {
        assertThat(status("/api/v1/orders/1")).isEqualTo(200);
        assertThat(status("/api/v1/admin/order-lines/1")).isEqualTo(200);
    }

    @Test
    void 내부_주소는_바깥에서_부를_수_없다() {
        assertThat(status("/internal/wallets/1/balance")).isEqualTo(404);
        assertThat(OtherServices.count("/internal/wallets/1/balance")).isZero();
    }
}
