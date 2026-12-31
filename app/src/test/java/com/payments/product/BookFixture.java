package com.payments.product;

import com.payments.common.Money;
import java.util.UUID;

public final class BookFixture {

    public static ProductService.RegisterCommand book() {
        String isbn = UUID.randomUUID().toString().substring(0, 13);
        return new ProductService.RegisterCommand(
                isbn, "Frog and Toad", "Arnold Lobel", 2, Money.of(2000), Money.of(10000));
    }

    private BookFixture() {}
}
