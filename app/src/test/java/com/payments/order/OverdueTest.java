package com.payments.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.order.application.OverdueService;
import com.payments.order.application.RentalService;
import com.payments.order.domain.OrderLine;
import com.payments.order.domain.RentalStatus;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.BatchRunner;
import com.payments.support.Concurrent;
import com.payments.support.TestData;
import com.payments.wallet.application.WalletService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class OverdueTest extends AbstractIntegrationTest {

    @Autowired OverdueService overdue;
    @Autowired RentalService rentals;
    @Autowired OrderService orders;
    @Autowired ApprovePaymentService approve;
    @Autowired WalletService wallets;
    @Autowired BatchRunner batch;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;

    long member;
    String orderNo;
    long lineId;
    LocalDate due;

    @BeforeEach
    void rented() {
        member = data.member();
        orderNo = orders.create(member, List.of(data.book(1))).orderNo();
        approve.approve(
                new ApprovePaymentService.Command(
                        member, "pk-" + UUID.randomUUID(), orderNo, Money.of(2000)));
        lineId = line().id();
        rentals.ship(lineId, "TRACK-" + lineId);
        rentals.deliver(lineId);
        due = line().dueDate();
    }

    OrderLine line() {
        return orders.get(member, orderNo).lines().getFirst();
    }

    long fee() {
        return jdbc.sql(
                        """
                        SELECT COALESCE(SUM(amount), 0)
                        FROM order_db.late_fee
                        WHERE order_line_id = ?
                        """)
                .param(lineId)
                .query(Long.class)
                .single();
    }

    String revenue() {
        return jdbc.sql(
                        """
                        SELECT GROUP_CONCAT(type, ' ', amount ORDER BY type)
                        FROM settlement_db.revenue_transaction
                        WHERE order_line_id = ? AND type <> 'RENTAL_FEE'
                        """)
                .param(lineId)
                .query(String.class)
                .single();
    }

    @Test
    void 같은_날을_두_번_돌려도_하루치만_붙는다() {
        overdue.process(lineId, due.plusDays(1));
        overdue.process(lineId, due.plusDays(1));
        overdue.process(lineId, due.plusDays(2));

        assertThat(line().status()).isEqualTo(RentalStatus.OVERDUE);
        assertThat(fee()).isEqualTo(600);
    }

    @Test
    void 늦게_반납하면_연체료만_빼고_보증금을_돌려준다() {
        overdue.process(lineId, due.plusDays(1));
        rentals.receive(lineId);
        rentals.inspect(lineId, RentalStatus.CLOSED, Money.zero());

        assertThat(wallets.get(member).available()).isEqualTo(Money.of(99_700));
        assertThat(revenue()).isEqualTo("LATE_FEE 300");
    }

    @Test
    void 삼십일을_넘기면_분실로_바꾸고_보증금을_가져온다() {
        overdue.process(lineId, due.plusDays(31));

        assertThat(line().status()).isEqualTo(RentalStatus.LOST);
        assertThat(wallets.get(member).available()).isEqualTo(Money.of(90_000));
        assertThat(revenue()).isEqualTo("DEPOSIT_FORFEIT 10000");
    }

    @Test
    void 이미_돌아온_책은_건너뛴다() {
        rentals.receive(lineId);
        overdue.process(lineId, due.plusDays(31));

        assertThat(line().status()).isEqualTo(RentalStatus.RETURNED);
        assertThat(fee()).isZero();
    }

    @Test
    void 반납과_분실_처리가_겹치면_하나만_된다() throws Exception {
        assertThat(
                        Concurrent.run(
                                2,
                                i -> {
                                    if (i == 0) {
                                        rentals.receive(lineId);
                                    } else {
                                        overdue.process(lineId, due.plusDays(31));
                                    }
                                }))
                .hasSizeLessThanOrEqualTo(1);

        long expected = line().status() == RentalStatus.LOST ? 0 : 10_000;
        assertThat(line().status()).isIn(RentalStatus.LOST, RentalStatus.RETURNED);
        assertThat(wallets.get(member).held()).isEqualTo(Money.of(expected));
    }

    @Test
    void 배치가_연체된_책을_모두_처리한다() {
        var job =
                batch.run(
                        "overdueJob",
                        due.plusDays(3),
                        Map.of("runId", UUID.randomUUID().toString()));

        assertThat(job.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(fee()).isEqualTo(300);
    }
}
