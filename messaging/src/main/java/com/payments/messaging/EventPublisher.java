package com.payments.messaging;

public interface EventPublisher {

    /** key가 같은 이벤트는 보낸 순서대로 도착한다. */
    void publish(String topic, String key, String type, Object payload);
}
