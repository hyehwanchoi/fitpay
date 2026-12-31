package com.payments.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.order.domain.Order;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.FakePg;
import com.payments.support.TestData;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class PaymentHistoryTest extends AbstractIntegrationTest {

    @Autowired ApprovePaymentService payments;
    @Autowired OrderService orders;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;

    String key = "pk-" + UUID.randomUUID();

    void pay() {
        long member = data.member();
        Order order = orders.create(member, List.of(data.book(1)));
        payments.approve(
                new ApprovePaymentService.Command(member, key, order.orderNo(), Money.of(2000)));
    }

    List<String> column(String sql) {
        return jdbc.sql(sql).param(key).query(String.class).list();
    }

    @Test
    void 상태가_바뀔_때마다_한_줄씩_남는다() {
        pay();

        assertThat(
                        column(
                                "SELECT CONCAT(from_status, '>', to_status) FROM"
                                        + " payment_db.payment_status_history WHERE payment_key = ?"
                                        + " ORDER BY id"))
                .containsExactly("READY>IN_PROGRESS", "IN_PROGRESS>DONE");
    }

    @Test
    void 답을_못_받은_호출도_남는다() {
        FakePg.slow("confirm");
        pay();

        assertThat(
                        column(
                                "SELECT CONCAT(api, ' ', result, ' ', pg_code) FROM"
                                        + " payment_db.pg_api_log WHERE payment_key = ?"))
                .containsExactly("APPROVE UNKNOWN PG_TIMEOUT");
        assertThat(
                        column(
                                "SELECT reason FROM payment_db.payment_status_history WHERE"
                                        + " payment_key = ? AND to_status = 'UNKNOWN'"))
                .containsExactly("PG_TIMEOUT");
    }

    @Test
    void PG_기록을_못_남겨도_결제는_된다() {
        jdbc.sql("RENAME TABLE payment_db.pg_api_log TO payment_db.pg_api_log_hidden").update();
        try {
            assertThatCode(this::pay).doesNotThrowAnyException();
        } finally {
            jdbc.sql("RENAME TABLE payment_db.pg_api_log_hidden TO payment_db.pg_api_log").update();
        }
    }
}
