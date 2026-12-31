package com.payments.order.application;

import org.springframework.stereotype.Service;

@Service
public class DropService {

    private final ProductPort products;
    private final DropGatePort gate;

    public DropService(ProductPort products, DropGatePort gate) {
        this.products = products;
        this.gate = gate;
    }

    /** DB에 표시하고 문지기에게 자리 수를 알려 준다. */
    public void open(long productId) {
        gate.open(productId, products.openDrop(productId));
    }
}
