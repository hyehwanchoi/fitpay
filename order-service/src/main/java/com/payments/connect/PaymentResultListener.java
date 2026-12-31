package com.payments.connect;

import com.payments.messaging.EventInbox;
import com.payments.order.application.OrderRepository;
import com.payments.order.application.OrderService;
import com.payments.order.domain.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** 결제 서비스가 보낸 결과로 신청을 마무리한다. */
@Component
class PaymentResultListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentResultListener.class);

    private final EventInbox inbox;
    private final ObjectMapper json;
    private final OrderService orders;
    private final OrderRepository repository;

    PaymentResultListener(
            EventInbox inbox, ObjectMapper json, OrderService orders, OrderRepository repository) {
        this.inbox = inbox;
        this.json = json;
        this.orders = orders;
        this.repository = repository;
    }

    @KafkaListener(topics = "payment.result.v1")
    void on(String message) {
        inbox.handle(
                "payment-result",
                message,
                event -> {
                    Result r = json.readValue(event.payload(), Result.class);
                    OrderStatus now = repository.find(r.orderNo()).orElseThrow().status();
                    if (now != OrderStatus.PAYMENT_PENDING) {
                        log.atWarn()
                                .addKeyValue("event.action", "saga.event_ignored")
                                .addKeyValue("orderNo", r.orderNo())
                                .addKeyValue("status", now)
                                .log("saga.event_ignored");
                        return;
                    }
                    switch (event.type()) {
                        case "PaymentApproved" -> orders.markPaid(r.orderNo());
                        case "PaymentFailed" -> orders.markPaymentFailed(r.orderNo(), r.reason());
                        default -> throw new IllegalArgumentException("모르는 이벤트 " + event.type());
                    }
                });
    }

    record Result(String orderNo, String reason) {}
}
