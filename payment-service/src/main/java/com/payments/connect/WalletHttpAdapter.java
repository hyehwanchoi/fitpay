package com.payments.connect;

import com.payments.common.Money;
import com.payments.config.AfterTransaction;
import com.payments.config.web.ServiceClients;
import com.payments.messaging.EventPublisher;
import com.payments.payment.application.WalletPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

@Component
class WalletHttpAdapter implements WalletPort {

    private final RestClient http;
    private final EventPublisher events;
    private final TransactionTemplate newTx;

    WalletHttpAdapter(
            ServiceClients clients,
            @Value("${services.wallet}") String url,
            EventPublisher events,
            PlatformTransactionManager tx) {
        this.http = clients.to(url + "/internal/wallets");
        this.events = events;
        this.newTx =
                new TransactionTemplate(
                        tx,
                        new DefaultTransactionDefinition(
                                TransactionDefinition.PROPAGATION_REQUIRES_NEW));
    }

    @Override
    public void use(long memberId, String paymentKey, Money amount) {
        // 답을 못 받으면 빠졌는지 알 수 없다. 그래서 부르기 전에 되돌리기부터 예약한다.
        AfterTransaction.onRollback(
                () -> newTx.executeWithoutResult(s -> refund(memberId, paymentKey, amount)));
        http.post()
                .uri("/{m}/use?paymentKey={k}&amount={a}", memberId, paymentKey, amount.amount())
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void refund(long memberId, String paymentKey, Money amount) {
        events.publish(
                "wallet.refund.v1",
                paymentKey,
                "RefundRequested",
                new Refund(memberId, paymentKey, amount));
    }

    record Refund(long memberId, String paymentKey, Money amount) {}
}
