package com.payments.messaging;

import com.payments.common.LogContext;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

/** 받은 이벤트를 한 번만 처리한다. 처리했다는 표시와 업무가 한 트랜잭션이다. */
@Component
public class EventInbox {

    private static final Logger log = LoggerFactory.getLogger(EventInbox.class);

    private final JdbcClient jdbc;
    private final ObjectMapper json;
    private final TransactionTemplate tx;
    private final Tracer tracer;
    private final String table;

    EventInbox(
            JdbcClient jdbc,
            ObjectMapper json,
            TransactionTemplate tx,
            Tracer tracer,
            @Value("${service.name}") String service) {
        this.jdbc = jdbc;
        this.json = json;
        this.tx = tx;
        this.tracer = tracer;
        this.table = service + "_db.processed_event";
    }

    public void handle(String consumer, String message, Consumer<EventEnvelope> work) {
        EventEnvelope event = json.readValue(message, EventEnvelope.class);
        Span span = continueFrom(event);
        try (var ignored = LogContext.with("traceId", event.traceId());
                var scope = tracer.withSpan(span)) {
            tx.executeWithoutResult(
                    status -> {
                        int first =
                                jdbc.sql(
                                                "INSERT IGNORE INTO "
                                                        + table
                                                        + " (consumer, event_id) VALUES (?, ?)")
                                        .params(consumer, event.eventId())
                                        .update();
                        if (first == 0) {
                            log.debug("이미 처리한 이벤트 {}", event.eventId());
                            return;
                        }
                        work.accept(event);
                    });
        } catch (RuntimeException e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }

    // 보낸 쪽의 번호에 이어 붙인다. 번호가 없는 소식이면 새로 시작한다.
    private Span continueFrom(EventEnvelope event) {
        var builder = tracer.spanBuilder().name("event " + event.type());
        if (event.traceId() != null && event.spanId() != null) {
            builder.setParent(
                    tracer.traceContextBuilder()
                            .traceId(event.traceId())
                            .spanId(event.spanId())
                            .sampled(true)
                            .build());
        }
        return builder.start();
    }
}
