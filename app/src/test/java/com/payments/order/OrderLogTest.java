package com.payments.order;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payments.support.AbstractIntegrationTest;
import com.payments.support.LogCapture;
import com.payments.support.TestData;
import java.util.UUID;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class OrderLogTest extends AbstractIntegrationTest {

    static final String TRACE = "4bf92f3577b34da6a3ce929d0e0e4736";

    @Autowired MockMvc mvc;
    @Autowired TestData data;

    @Test
    void 신청하면_한_줄이_남고_누가_무엇을_했는지_보인다() throws Exception {
        String token = data.login().accessToken();
        try (var logs = new LogCapture()) {
            mvc.perform(
                            post("/api/v1/orders")
                                    .header("Authorization", "Bearer " + token)
                                    .header("traceparent", "00-" + TRACE + "-00f067aa0ba902b7-01")
                                    .header("Idempotency-Key", UUID.randomUUID())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"productIds\": [" + data.book(1) + "]}"))
                    .andExpect(status().isCreated());

            assertThat(logs.events("order.created"))
                    .singleElement(as(InstanceOfAssertFactories.map(String.class, String.class)))
                    .containsEntry("traceId", TRACE)
                    .containsEntry("accent.amount", "2000")
                    .containsKeys("memberId", "orderNo");
        }
    }

    @Test
    void 요청이_끝나면_메모가_비어_있다() throws Exception {
        mvc.perform(get("/api/v1/products?level=2"));

        assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
    }
}
