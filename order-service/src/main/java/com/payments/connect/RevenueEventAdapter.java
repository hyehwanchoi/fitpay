package com.payments.connect;

import com.payments.messaging.EventPublisher;
import com.payments.order.application.RevenuePort;
import java.util.List;
import org.springframework.stereotype.Component;

/** 매출 소식을 카프카로 보낸다. */
@Component
class RevenueEventAdapter implements RevenuePort {

    private final EventPublisher events;

    RevenueEventAdapter(EventPublisher events) {
        this.events = events;
    }

    @Override
    public void publish(List<Revenue> revenues) {
        events.publish(
                "order.revenue.v1", revenues.getFirst().sourceTxId(), "RevenueRecorded", revenues);
    }
}
