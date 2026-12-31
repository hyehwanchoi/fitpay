package com.payments.messaging;

import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 적어 둔 소식을 순서대로 카프카에 보낸다. */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH = 100;

    private final JdbcClient jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate tx;
    private final String table;

    OutboxRelay(
            JdbcClient jdbc,
            KafkaTemplate<String, String> kafka,
            TransactionTemplate tx,
            @Value("${service.name}") String service) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.tx = tx;
        this.table = service + "_db.outbox";
    }

    @Scheduled(fixedDelayString = "500ms")
    public void send() {
        tx.executeWithoutResult(
                s -> {
                    for (Row row : pending()) {
                        try {
                            kafka.send(row.topic(), row.eventKey(), row.message())
                                    .get(5, TimeUnit.SECONDS);
                        } catch (Exception e) {
                            // 순서를 지키려고 여기서 멈춘다. 뒤의 것도 다음 차례에 함께 보낸다.
                            log.atWarn()
                                    .addKeyValue("event.action", "outbox.send_failed")
                                    .setCause(e)
                                    .log("outbox.send_failed");
                            return;
                        }
                        jdbc.sql(
                                        "UPDATE "
                                                + table
                                                + " SET status = 'SENT', sent_at = NOW(6) WHERE id"
                                                + " = ?")
                                .param(row.id())
                                .update();
                    }
                });
    }

    // 서버가 두 대면 한쪽이 잡은 줄은 건너뛴다.
    private List<Row> pending() {
        return jdbc.sql(
                        "SELECT id, topic, event_key, message FROM "
                                + table
                                + " WHERE status = 'PENDING' ORDER BY id LIMIT "
                                + BATCH
                                + " FOR UPDATE SKIP LOCKED")
                .query(Row.class)
                .list();
    }

    record Row(long id, String topic, String eventKey, String message) {}
}
