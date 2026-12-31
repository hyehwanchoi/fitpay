package com.payments.connect;

import com.payments.config.web.ServiceClients;
import com.payments.order.application.MemberPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
class MemberHttpAdapter implements MemberPort {

    private final RestClient http;

    MemberHttpAdapter(ServiceClients clients, @Value("${services.member}") String url) {
        this.http = clients.to(url);
    }

    @Override
    public void requireActive(long memberId) {
        http.post()
                .uri("/internal/members/{id}/require-active", memberId)
                .retrieve()
                .toBodilessEntity();
    }
}
