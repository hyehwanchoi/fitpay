package com.payments.connect;

import com.payments.common.Money;
import com.payments.messaging.EventInbox;
import com.payments.settlement.application.RevenueService;
import com.payments.settlement.domain.RevenueTransaction;
import com.payments.settlement.domain.RevenueType;
import java.time.Instant;
import java.util.Arrays;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** 신청 서비스가 보낸 매출 소식을 받는다. 저장하는 규칙은 RevenueService 그대로다. */
@Component
class RevenueListener {

    private final EventInbox inbox;
    private final ObjectMapper json;
    private final RevenueService service;

    RevenueListener(EventInbox inbox, ObjectMapper json, RevenueService service) {
        this.inbox = inbox;
        this.json = json;
        this.service = service;
    }

    @KafkaListener(topics = "order.revenue.v1")
    void on(String message) {
        inbox.handle(
                "revenue",
                message,
                event ->
                        service.record(
                                Arrays.stream(json.readValue(event.payload(), Revenue[].class))
                                        .map(Revenue::toTransaction)
                                        .toList()));
    }

    record Revenue(
            String sourceTxId,
            long orderLineId,
            RevenueType type,
            Money amount,
            Instant occurredAt) {
        RevenueTransaction toTransaction() {
            return new RevenueTransaction(sourceTxId, orderLineId, type, amount, occurredAt);
        }
    }
}
