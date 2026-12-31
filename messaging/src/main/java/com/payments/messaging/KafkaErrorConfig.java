package com.payments.messaging;

import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

/** 잠깐 쉬며 세 번 다시 해 보고, 그래도 안 되면 .dlt 토픽으로 옮긴다. */
@Configuration
class KafkaErrorConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorConfig.class);

    @Bean
    CommonErrorHandler errorHandler(KafkaTemplate<String, String> kafka) {
        var recoverer =
                new DeadLetterPublishingRecoverer(
                        kafka,
                        (record, e) -> {
                            log.atError()
                                    .addKeyValue("event.action", "event.dead_lettered")
                                    .addKeyValue("topic", record.topic())
                                    .setCause(e)
                                    .log("event.dead_lettered");
                            return new TopicPartition(record.topic() + ".dlt", -1); // -1은 아무 칸이나
                        });
        var backOff = new ExponentialBackOff(200, 2);
        backOff.setMaxAttempts(3);
        return new DefaultErrorHandler(recoverer, backOff);
    }
}
