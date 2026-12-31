package com.payments.connect;

import com.payments.config.AfterTransaction;
import com.payments.config.web.ServiceClients;
import com.payments.order.application.ProductPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** ProductPort를 HTTP로 구현한다. 부르는 쪽인 OrderService는 바뀌지 않는다. */
@Component
class ProductHttpAdapter implements ProductPort {

    private final RestClient http;

    ProductHttpAdapter(ServiceClients clients, @Value("${services.product}") String url) {
        this.http = clients.to(url + "/internal/products");
    }

    @Override
    public BookSnapshot load(long productId) {
        return http.get().uri("/{id}", productId).retrieve().body(BookSnapshot.class);
    }

    @Override
    public void reserve(long productId) {
        post(productId, "reserve");
        AfterTransaction.onRollback(() -> release(productId));
    }

    @Override
    public void release(long productId) {
        post(productId, "release");
    }

    @Override
    public int openDrop(long productId) {
        return http.post().uri("/{id}/drop-open", productId).retrieve().body(Integer.class);
    }

    private void post(long productId, String action) {
        http.post().uri("/{id}/{action}", productId, action).retrieve().toBodilessEntity();
    }
}
