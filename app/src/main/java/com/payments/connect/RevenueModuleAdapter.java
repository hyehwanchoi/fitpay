package com.payments.connect;

import com.payments.order.application.RevenuePort;
import com.payments.settlement.application.RevenueService;
import com.payments.settlement.domain.RevenueTransaction;
import com.payments.settlement.domain.RevenueType;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** 신청의 소식을 매출 모듈에 전달한다. */
@Component
class RevenueModuleAdapter implements RevenuePort {

    private final ApplicationEventPublisher events;
    private final RevenueService service;

    RevenueModuleAdapter(ApplicationEventPublisher events, RevenueService service) {
        this.events = events;
        this.service = service;
    }

    @Override
    public void publish(List<Revenue> revenues) {
        events.publishEvent(new RevenueMessage(revenues));
    }

    // 신청의 트랜잭션이 커밋된 다음에만 불린다. 롤백된 결제가 매출로 잡히지 않는다.
    @TransactionalEventListener
    void on(RevenueMessage message) {
        service.record(
                message.revenues().stream()
                        .map(
                                r ->
                                        new RevenueTransaction(
                                                r.sourceTxId(),
                                                r.orderLineId(),
                                                RevenueType.valueOf(r.type()),
                                                r.amount(),
                                                r.occurredAt()))
                        .toList());
    }

    record RevenueMessage(List<Revenue> revenues) {}
}
