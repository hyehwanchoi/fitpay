package com.payments.connect;

import com.payments.order.application.ProductPort;
import com.payments.product.Product;
import com.payments.product.ProductService;
import org.springframework.stereotype.Component;

/** 신청이 부탁한 일을 같은 앱 안의 책 모듈에 전달한다. 9주차에는 HTTP 호출로 바뀐다. */
@Component
class ProductModuleAdapter implements ProductPort {

    private final ProductService products;

    ProductModuleAdapter(ProductService products) {
        this.products = products;
    }

    @Override
    public BookSnapshot load(long productId) {
        Product p = products.get(productId);
        p.requireOnRental();
        return new BookSnapshot(p.id(), p.title(), p.rentalFee(), p.deposit(), p.dropOpen());
    }

    @Override
    public void reserve(long productId) {
        products.reserve(productId);
    }

    @Override
    public int openDrop(long productId) {
        return products.openDrop(productId);
    }

    @Override
    public void release(long productId) {
        products.release(productId);
    }
}
