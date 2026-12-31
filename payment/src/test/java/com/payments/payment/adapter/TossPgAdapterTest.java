package com.payments.payment.adapter;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.payments.common.Money;
import com.payments.payment.application.PgPort;
import com.payments.payment.application.PgResult;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

class TossPgAdapterTest {

    @RegisterExtension
    static WireMockExtension toss =
            WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    PgPort pg =
            new TossPgAdapter(
                    new PgProperties(
                            toss.baseUrl(),
                            "test_sk",
                            Duration.ofSeconds(1),
                            Duration.ofSeconds(1)),
                    mock(PgApiLogWriter.class));

    @Test
    void 승인을_요청하고_성공을_받는다() {
        toss.stubFor(
                post("/v1/payments/confirm")
                        .willReturn(okJson("{\"status\": \"DONE\", \"method\": \"카드\"}")));

        assertThat(pg.approve("pk-1", "O-1", Money.of(6000))).isEqualTo(PgResult.success("DONE"));

        toss.verify(
                postRequestedFor(urlEqualTo("/v1/payments/confirm"))
                        .withHeader("Authorization", equalTo("Basic dGVzdF9zazo="))
                        .withRequestBody(
                                equalToJson(
                                        "{\"paymentKey\": \"pk-1\", \"orderId\": \"O-1\","
                                                + " \"amount\": 6000}")));
    }

    @Test
    void 카드가_거절되면_이유를_받는다() {
        toss.stubFor(
                post("/v1/payments/confirm")
                        .willReturn(
                                jsonResponse(
                                        "{\"code\": \"REJECT_CARD_PAYMENT\", \"message\": \"한도"
                                                + " 초과\"}",
                                        403)));

        assertThat(pg.approve("pk-1", "O-1", Money.of(6000)))
                .isEqualTo(PgResult.rejected("REJECT_CARD_PAYMENT"));
    }

    @Test
    void PG_서버_오류는_거절이_아니라_모름이다() {
        toss.stubFor(post("/v1/payments/confirm").willReturn(serverError()));

        assertThat(pg.approve("pk-1", "O-1", Money.of(6000)).outcome())
                .isEqualTo(PgResult.Outcome.UNKNOWN);
    }

    @Test
    void 답이_늦으면_모름이다() {
        toss.stubFor(
                post("/v1/payments/confirm")
                        .willReturn(okJson("{\"status\": \"DONE\"}").withFixedDelay(2500)));

        assertThat(pg.approve("pk-1", "O-1", Money.of(6000)))
                .isEqualTo(PgResult.unknown("PG_TIMEOUT"));
    }

    @Test
    void 조회는_실패하면_다시_해_본다() {
        toss.stubFor(
                WireMock.get("/v1/payments/pk-retry")
                        .inScenario("r")
                        .whenScenarioStateIs(STARTED)
                        .willReturn(serverError())
                        .willSetStateTo("2"));
        toss.stubFor(
                WireMock.get("/v1/payments/pk-retry")
                        .inScenario("r")
                        .whenScenarioStateIs("2")
                        .willReturn(serverError())
                        .willSetStateTo("3"));
        toss.stubFor(
                WireMock.get("/v1/payments/pk-retry")
                        .inScenario("r")
                        .whenScenarioStateIs("3")
                        .willReturn(okJson("{\"status\": \"DONE\"}")));

        assertThat(pg.find("pk-retry")).isEqualTo(PgResult.success("DONE"));
        toss.verify(3, getRequestedFor(urlEqualTo("/v1/payments/pk-retry")));
    }

    @Test
    void 승인은_절대_다시_보내지_않는다() {
        toss.resetRequests();
        toss.stubFor(post("/v1/payments/confirm").willReturn(serverError()));

        pg.approve("pk-1", "O-1", Money.of(6000));

        toss.verify(1, postRequestedFor(urlEqualTo("/v1/payments/confirm")));
    }

    @Test
    void 이미_처리했다는_답도_모름으로_본다() {
        toss.stubFor(
                post("/v1/payments/confirm")
                        .willReturn(
                                jsonResponse("{\"code\": \"ALREADY_PROCESSED_PAYMENT\"}", 400)));

        assertThat(pg.approve("pk-1", "O-1", Money.of(6000)).outcome())
                .isEqualTo(PgResult.Outcome.UNKNOWN);
    }

    @Test
    void 취소할_때는_같은_취소임을_알리는_키를_보낸다() {
        toss.stubFor(
                post("/v1/payments/pk-1/cancel")
                        .willReturn(okJson("{\"status\": \"PARTIAL_CANCELED\"}")));

        pg.cancel("pk-1", "C-1", Money.of(1000), "단순 변심");

        toss.verify(
                postRequestedFor(urlEqualTo("/v1/payments/pk-1/cancel"))
                        .withHeader("Idempotency-Key", equalTo("C-1"))
                        .withRequestBody(matchingJsonPath("$.cancelAmount", equalTo("1000"))));
    }
}
