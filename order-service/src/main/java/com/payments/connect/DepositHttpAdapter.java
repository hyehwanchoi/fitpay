package com.payments.connect;

import com.payments.common.Money;
import com.payments.config.web.ServiceClients;
import com.payments.order.application.DepositPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
class DepositHttpAdapter implements DepositPort {

    private final RestClient http;

    DepositHttpAdapter(ServiceClients clients, @Value("${services.wallet}") String url) {
        this.http = clients.to(url + "/internal/deposits");
    }

    @Override
    public void hold(long memberId, long orderLineId, Money amount) {
        http.post()
                .uri("/{line}/hold?memberId={m}&amount={a}", orderLineId, memberId, amount.amount())
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void settle(long orderLineId, Money forfeit) {
        http.post()
                .uri("/{line}/settle?forfeit={f}", orderLineId, forfeit.amount())
                .retrieve()
                .toBodilessEntity();
    }
}
