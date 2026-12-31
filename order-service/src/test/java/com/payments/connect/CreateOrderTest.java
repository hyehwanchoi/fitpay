package com.payments.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.support.AbstractServiceTest;
import com.payments.support.OtherServices;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CreateOrderTest extends AbstractServiceTest {

    @Autowired OrderService orders;

    static final String BOOK = "/internal/products/7";

    @BeforeEach
    void book() {
        OtherServices.reply("/internal/members/1/require-active", 200, "");
        OtherServices.reply(
                BOOK,
                200,
                "{\"productId\": 7, \"title\": \"Frog\", \"rentalFee\": {\"amount\": 2000},"
                        + " \"deposit\": {\"amount\": 10000}, \"dropOpen\": false}");
        OtherServices.reply(BOOK + "/reserve", 200, "");
        OtherServices.reply(BOOK + "/release", 200, "");
    }

    Object codeOf(List<Long> books) {
        return catchThrowableOfType(BusinessException.class, () -> orders.create(1L, books))
                .errorCode();
    }

    @Test
    void 책_서비스에_물어보고_신청을_만든다() {
        var order = orders.create(1L, List.of(7L));

        assertThat(order.totalRentalFee()).isEqualTo(Money.of(2000));
        String deposit = "/internal/deposits/" + order.lines().getFirst().id();
        OtherServices.reply(deposit + "/settle", 200, "");
        orders.cancel(1L, order.orderNo());
        assertThat(OtherServices.count(BOOK + "/release")).isEqualTo(1);
    }

    @Test
    void 거절한_이유가_그대로_전해진다() {
        OtherServices.refuse(BOOK + "/reserve", ErrorCode.PRODUCT_OUT_OF_STOCK);

        assertThat(codeOf(List.of(7L))).isEqualTo(ErrorCode.PRODUCT_OUT_OF_STOCK);
    }

    @Test
    void 답이_늦으면_기다리지_않는다() {
        OtherServices.slow(BOOK, 5000);

        assertThat(codeOf(List.of(7L))).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE);
    }

    @Test
    void 두_번째_책에서_실패하면_첫_번째_책을_돌려놓는다() {
        OtherServices.refuse("/internal/products/8", ErrorCode.PRODUCT_NOT_ON_RENTAL);

        assertThat(codeOf(List.of(7L, 8L))).isEqualTo(ErrorCode.PRODUCT_NOT_ON_RENTAL);
        assertThat(OtherServices.count(BOOK + "/release")).isEqualTo(1);
    }
}
