package com.payments.messaging;

import java.time.Instant;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** 카프카로 바로 보내지 않고 outbox 테이블에 적는다. 부른 쪽의 트랜잭션에 함께 들어간다. */
@Component
class OutboxEventPublisher implements EventPublisher {

    private final JdbcClient jdbc;
    private final ObjectMapper json;
    private final String table;

    OutboxEventPublisher(
            JdbcClient jdbc, ObjectMapper json, @Value("${service.name}") String service) {
        this.jdbc = jdbc;
        this.json = json;
        this.table = service + "_db.outbox";
    }

    @Override
    public void publish(String topic, String key, String type, Object payload) {
        var event =
                new EventEnvelope(
                        UUID.randomUUID().toString(),
                        type,
                        Instant.now(),
                        MDC.get("traceId"),
                        MDC.get("spanId"),
                        json.writeValueAsString(payload));
        jdbc.sql(
                        "INSERT INTO "
                                + table
                                + " (event_id, topic, event_key, message) VALUES (?, ?, ?, ?)")
                .params(event.eventId(), topic, key, json.writeValueAsString(event))
                .update();
    }
}
