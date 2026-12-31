package com.payments.settlement;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.payment.application.CancelPaymentService;
import com.payments.settlement.application.RevenueService;
import com.payments.settlement.domain.RevenueTransaction;
import com.payments.settlement.domain.RevenueType;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.TestData;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class RevenueCollectTest extends AbstractIntegrationTest {

    @Autowired OrderService orders;
    @Autowired ApprovePaymentService approve;
    @Autowired CancelPaymentService cancel;
    @Autowired RevenueService revenue;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;

    long member;
    String orderNo;
    String key = "pk-" + UUID.randomUUID();

    @BeforeEach
    void paid() {
        member = data.member();
        orderNo =
                orders.create(member, List.of(data.book(1), data.book(1), data.book(1))).orderNo();
        approve.approve(
                new ApprovePaymentService.Command(
                        member, key, orderNo, Money.of(4000), Money.of(2000)));
    }

    List<String> rows() {
        return jdbc.sql(
                        """
                        SELECT CONCAT(type, ' ', amount)
                        FROM settlement_db.revenue_transaction
                        WHERE source_tx_id = ?
                        ORDER BY id
                        """)
                .param(orderNo)
                .query(String.class)
                .list();
    }

    @Test
    void 세_권을_빌리면_세_줄이_생기고_보증금은_없다() {
        assertThat(rows()).containsExactly("RENTAL_FEE 2000", "RENTAL_FEE 2000", "RENTAL_FEE 2000");
    }

    @Test
    void 취소하면_줄이는_줄이_생긴다() {
        cancel.cancelAll(member, key, "단순 변심");

        assertThat(rows()).hasSize(6).endsWith("RENTAL_CANCEL 2000");
    }

    @Test
    void 같은_소식이_두_번_와도_한_번만_적는다() {
        var tx =
                new RevenueTransaction(
                        orderNo, 999L, RevenueType.LATE_FEE, Money.of(300), Instant.now());
        revenue.record(List.of(tx));
        revenue.record(List.of(tx));

        assertThat(rows()).filteredOn(r -> r.startsWith("LATE_FEE")).hasSize(1);
    }
}
