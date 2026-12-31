package com.payments.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;

import com.payments.support.AbstractServiceTest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

class OutboxTest extends AbstractServiceTest {

    @Autowired EventPublisher events;
    @Autowired OutboxRelay relay;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcClient jdbc;

    @SuppressWarnings("rawtypes")
    @MockitoSpyBean
    KafkaTemplate kafka;

    String key = UUID.randomUUID().toString();

    void publish() {
        tx.executeWithoutResult(
                s -> events.publish("test.outbox.v1", key, "Test", Map.of("hello", "world")));
    }

    List<String> statuses() {
        return jdbc.sql("SELECT status FROM order_db.outbox WHERE event_key = ?")
                .param(key)
                .query(String.class)
                .list();
    }

    @Test
    void 롤백되면_소식도_없다() {
        tx.executeWithoutResult(
                s -> {
                    events.publish("test.outbox.v1", key, "Test", Map.of());
                    s.setRollbackOnly();
                });

        assertThat(statuses()).isEmpty();
    }

    @Test
    void 적어_둔_소식을_보내고_표시한다() {
        publish();
        assertThat(statuses()).containsExactly("PENDING");

        relay.send();

        assertThat(statuses()).containsExactly("SENT");
        verify(kafka).send(eq("test.outbox.v1"), eq(key), contains("hello"));
    }

    @Test
    void 카프카가_아프면_남겨_두고_다음에_보낸다() {
        publish();
        doReturn(CompletableFuture.failedFuture(new IllegalStateException("카프카 꺼짐")))
                .doCallRealMethod()
                .when(kafka)
                .send(anyString(), eq(key), anyString());

        relay.send();
        assertThat(statuses()).containsExactly("PENDING");

        relay.send();
        assertThat(statuses()).containsExactly("SENT");
    }
}
