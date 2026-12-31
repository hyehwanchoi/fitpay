package com.payments.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import java.time.Instant;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class OrderTest {

    static final Instant NOW = Instant.parse("2026-12-30T01:00:00Z");

    static OrderLine book(long productId) {
        return OrderLine.request(productId, "책" + productId, Money.of(2000), Money.of(10000));
    }

    Order order = Order.create("O-1", 7L, List.of(book(1), book(2), book(3)), NOW);

    @Test
    void 대여료와_보증금을_따로_더한다() {
        assertThat(order.totalRentalFee()).isEqualTo(Money.of(6000));
        assertThat(order.totalDeposit()).isEqualTo(Money.of(30000));
    }

    @Test
    void 한_권도_없거나_여섯_권이면_안_된다() {
        assertThatThrownBy(() -> Order.create("O-2", 7L, List.of(), NOW))
                .isInstanceOf(BusinessException.class);
        var six = LongStream.rangeClosed(1, 6).mapToObj(OrderTest::book).toList();
        assertThatThrownBy(() -> Order.create("O-2", 7L, six, NOW))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 같은_책을_두_번_담을_수_없다() {
        assertThatThrownBy(() -> Order.create("O-2", 7L, List.of(book(1), book(1)), NOW))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 결제하면_책도_모두_결제_완료가_된다() {
        order.startPayment();
        order.markPaid();

        assertThat(order.status()).isEqualTo(OrderStatus.PAID);
        assertThat(order.lines()).allMatch(l -> l.status() == RentalStatus.PAID);
    }

    @Test
    void 취소는_한_번만_된다() {
        order.cancel("MEMBER_CANCEL");

        assertThatThrownBy(() -> order.cancel("MEMBER_CANCEL"))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ILLEGAL_STATE_TRANSITION);
    }

    @Test
    void 바뀐_상태를_기억한다() {
        order.cancel("MEMBER_CANCEL");

        assertThat(order.changes())
                .hasSize(4)
                .first()
                .isEqualTo(new StatusChange(null, "CREATED", "CANCELED", "MEMBER_CANCEL"));
    }
}
