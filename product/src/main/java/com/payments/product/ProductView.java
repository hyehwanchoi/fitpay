package com.payments.product;

/** 화면에 보여 줄 책 정보. 캐시에 이 모양 그대로 저장한다. */
public record ProductView(
        Long id,
        String isbn,
        String title,
        String author,
        int level,
        long rentalFee,
        long deposit,
        int availableCount,
        String status) {

    static ProductView from(Product p) {
        return new ProductView(
                p.id(),
                p.isbn(),
                p.title(),
                p.author(),
                p.level(),
                p.rentalFee().amount(),
                p.deposit().amount(),
                p.availableCount(),
                p.status().name());
    }
}
