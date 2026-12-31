package com.payments.order.adapter;

import com.payments.common.LogContext;
import com.payments.order.application.OrderService;
import java.util.UUID;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class OrderScheduler {

    private final OrderService orders;

    OrderScheduler(OrderService orders) {
        this.orders = orders;
    }

    @Scheduled(fixedDelayString = "1m")
    void expire() {
        try (var ignored = LogContext.with("traceId", "job-" + UUID.randomUUID())) {
            orders.expireOverdue();
        }
    }
}
