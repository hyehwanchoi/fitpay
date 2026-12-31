package com.payments.connect;

import com.payments.common.Money;
import com.payments.product.Product;
import com.payments.product.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 다른 서비스가 부르는 주소. 규칙은 ProductService에 그대로 있다. */
@RestController
@RequestMapping("/internal/products/{id}")
class InternalProductController {

    private final ProductService products;

    InternalProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping
    Snapshot load(@PathVariable long id) {
        Product p = products.get(id);
        p.requireOnRental();
        return new Snapshot(p.id(), p.title(), p.rentalFee(), p.deposit(), p.dropOpen());
    }

    @PostMapping("/reserve")
    void reserve(@PathVariable long id) {
        products.reserve(id);
    }

    @PostMapping("/release")
    void release(@PathVariable long id) {
        products.release(id);
    }

    @PostMapping("/drop-open")
    int openDrop(@PathVariable long id) {
        return products.openDrop(id);
    }

    record Snapshot(
            long productId, String title, Money rentalFee, Money deposit, boolean dropOpen) {}
}
