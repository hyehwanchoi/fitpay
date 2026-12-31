package com.payments.connect;

import com.payments.common.Money;
import com.payments.config.AfterTransaction;
import com.payments.config.web.ServiceClients;
import com.payments.messaging.EventPublisher;
import com.payments.payment.application.OrderPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

@Component
class OrderHttpAdapter implements OrderPort {

    private final RestClient http;
    private final EventPublisher events;
    private final TransactionTemplate newTx;

    OrderHttpAdapter(
            ServiceClients clients,
            @Value("${services.order}") String url,
            EventPublisher events,
            PlatformTransactionManager tx) {
        this.http = clients.to(url + "/internal/orders");
        this.events = events;
        this.newTx =
                new TransactionTemplate(
                        tx,
                        new DefaultTransactionDefinition(
                                TransactionDefinition.PROPAGATION_REQUIRES_NEW));
    }

    @Override
    public Money startPayment(long memberId, String orderNo) {
        AfterTransaction.onRollback(
                () -> newTx.executeWithoutResult(s -> markPaymentFailed(orderNo, "ROLLED_BACK")));
        return http.post()
                .uri("/{no}/start-payment?memberId={m}", orderNo, memberId)
                .retrieve()
                .body(Money.class);
    }

    @Override
    public void markPaid(String orderNo) {
        events.publish("payment.result.v1", orderNo, "PaymentApproved", new Result(orderNo, null));
    }

    @Override
    public void markPaymentFailed(String orderNo, String reason) {
        events.publish("payment.result.v1", orderNo, "PaymentFailed", new Result(orderNo, reason));
    }

    record Result(String orderNo, String reason) {}

    @Override
    public void cancelPaid(long memberId, String orderNo) {
        http.post()
                .uri("/{no}/cancel-paid?memberId={m}", orderNo, memberId)
                .retrieve()
                .toBodilessEntity();
    }
}
