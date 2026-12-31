package com.payments.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.order.application.OrderRepository;
import com.payments.order.domain.Order;
import com.payments.order.domain.OrderLine;
import com.payments.order.domain.OrderStatus;
import com.payments.support.AbstractIntegrationTest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class OrderRepositoryTest extends AbstractIntegrationTest {

    @Autowired OrderRepository orders;
    @Autowired JdbcClient jdbc;

    Order saved() {
        var lines =
                List.of(
                        OrderLine.request(1, "책1", Money.of(2000), Money.of(10000)),
                        OrderLine.request(2, "책2", Money.of(1000), Money.of(8000)));
        return orders.insert(Order.create("O-" + UUID.randomUUID(), 7L, lines, Instant.now()));
    }

    @Test
    void 저장한_그대로_읽는다() {
        Order found = orders.find(saved().orderNo()).orElseThrow();

        assertThat(found.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(found.lines()).extracting(OrderLine::title).containsExactly("책1", "책2");
        assertThat(found.totalRentalFee()).isEqualTo(Money.of(3000));
    }

    @Test
    void 상태가_바뀌면_이력이_남는다() {
        Order order = saved();
        order.cancel("MEMBER_CANCEL");
        orders.saveChanges(order);

        assertThat(orders.find(order.orderNo()).orElseThrow().status())
                .isEqualTo(OrderStatus.CANCELED);
        assertThat(
                        jdbc.sql(
                                        "SELECT COUNT(*) FROM order_db.order_status_history WHERE"
                                                + " order_id = ?")
                                .param(order.id())
                                .query(Integer.class)
                                .single())
                .isEqualTo(3);
    }

    @Test
    void 같은_신청을_두_곳에서_취소하면_나중_것은_거절된다() {
        String orderNo = saved().orderNo();
        Order first = orders.find(orderNo).orElseThrow();
        Order second = orders.find(orderNo).orElseThrow();
        first.cancel("MEMBER_CANCEL");
        second.cancel("MEMBER_CANCEL");
        orders.saveChanges(first);

        assertThatThrownBy(() -> orders.saveChanges(second))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CONCURRENT_UPDATE);
    }
}
