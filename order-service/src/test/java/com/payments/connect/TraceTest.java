package com.payments.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.payments.support.AbstractServiceTest;
import com.payments.support.OtherServices;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureTracing
class TraceTest extends AbstractServiceTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;

    @Test
    void 받은_번호가_부르는_곳과_보내는_소식까지_이어진다() throws Exception {
        long member = ThreadLocalRandom.current().nextLong(1_000_000_000L);
        OtherServices.reply("/internal/members/" + member + "/require-active", 200, "");
        OtherServices.reply(
                "/internal/products/7",
                200,
                "{\"productId\": 7, \"title\": \"Frog\", \"rentalFee\": {\"amount\": 2000},"
                        + " \"deposit\": {\"amount\": 10000}, \"dropOpen\": false}");
        OtherServices.reply("/internal/products/7/reserve", 200, "");
        String traceId = UUID.randomUUID().toString().replace("-", "");

        var response =
                mvc.perform(
                                post("/api/v1/orders")
                                        .with(
                                                jwt().jwt(
                                                                j ->
                                                                        j.subject("" + member)
                                                                                .claim(
                                                                                        "role",
                                                                                        "BUYER")))
                                        .header(
                                                "traceparent",
                                                "00-" + traceId + "-00f067aa0ba902b7-01")
                                        .header("Idempotency-Key", UUID.randomUUID().toString())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"productIds\": [7]}"))
                        .andReturn()
                        .getResponse();

        assertThat(response.getStatus()).isBetween(200, 201);
        assertThat(response.getHeader("X-Trace-Id")).isEqualTo(traceId);
        assertThat(OtherServices.lastHeader("/internal/products/7", "traceparent"))
                .contains(traceId);
    }
}
