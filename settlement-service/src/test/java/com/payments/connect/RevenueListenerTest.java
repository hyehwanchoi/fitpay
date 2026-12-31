package com.payments.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.payments.support.AbstractServiceTest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;

class RevenueListenerTest extends AbstractServiceTest {

    static final String TOPIC = "order.revenue.v1";

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired ConsumerFactory<String, String> consumers;
    @Autowired JdbcClient jdbc;

    String orderNo = "O-" + UUID.randomUUID();

    String event(String eventId, String type) {
        String payload =
                "[{\\\"sourceTxId\\\": \\\"%s\\\", \\\"orderLineId\\\": 1, \\\"type\\\": \\\"%s\\\", \\\"amount\\\": {\\\"amount\\\": 2000}, \\\"occurredAt\\\": \\\"2026-03-01T01:00:00Z\\\"}]"
                        .formatted(orderNo, type);
        return "{\"eventId\": \"%s\", \"type\": \"RevenueRecorded\", \"occurredAt\": \"2026-03-01T01:00:00Z\", \"traceId\": \"t-1\", \"payload\": \"%s\"}"
                .formatted(eventId, payload);
    }

    List<String> rows() {
        return jdbc.sql(
                        """
                        SELECT type
                        FROM settlement_db.revenue_transaction
                        WHERE source_tx_id = ?
                        ORDER BY id
                        """)
                .param(orderNo)
                .query(String.class)
                .list();
    }

    @Test
    void 같은_소식이_두_번_와도_한_번만_적는다() {
        String same = event(UUID.randomUUID().toString(), "RENTAL_FEE");
        kafka.send(TOPIC, orderNo, same);
        kafka.send(TOPIC, orderNo, same);
        kafka.send(TOPIC, orderNo, event(UUID.randomUUID().toString(), "LATE_FEE"));

        await().untilAsserted(() -> assertThat(rows()).containsExactly("RENTAL_FEE", "LATE_FEE"));
    }

    @Test
    void 깨진_소식은_따로_두고_다음_소식을_처리한다() {
        kafka.send(TOPIC, orderNo, event(UUID.randomUUID().toString(), "모르는종류"));
        kafka.send(TOPIC, orderNo, event(UUID.randomUUID().toString(), "RENTAL_FEE"));

        await().atMost(Duration.ofSeconds(20))
                .untilAsserted(() -> assertThat(rows()).containsExactly("RENTAL_FEE"));
        try (var consumer = consumers.createConsumer("dlt-" + orderNo, "test")) {
            consumer.subscribe(List.of(TOPIC + ".dlt"));
            List<String> dead = new ArrayList<>();
            await().atMost(Duration.ofSeconds(20))
                    .until(
                            () -> {
                                consumer.poll(Duration.ofMillis(500))
                                        .forEach(r -> dead.add(r.key()));
                                return dead.contains(orderNo);
                            });
        }
    }
}
