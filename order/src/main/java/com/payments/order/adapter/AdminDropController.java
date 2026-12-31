package com.payments.order.adapter;

import com.payments.order.application.DropService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AdminDropController {

    private final DropService drops;

    AdminDropController(DropService drops) {
        this.drops = drops;
    }

    @PostMapping("/api/v1/admin/products/{productId}/drop-open")
    void open(@PathVariable long productId) {
        drops.open(productId);
    }
}
