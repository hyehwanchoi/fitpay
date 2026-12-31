package com.payments.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class DatabaseTest extends AbstractIntegrationTest {

    @Autowired JdbcClient jdbc;

    @Test
    void 데이터베이스에_연결된다() {
        assertThat(jdbc.sql("SELECT 1").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void 컨텍스트마다_데이터베이스가_있다() {
        var names =
                jdbc.sql(
                                "SELECT schema_name FROM information_schema.schemata WHERE"
                                        + " schema_name LIKE '%\\_db'")
                        .query(String.class)
                        .list();

        assertThat(names)
                .containsExactlyInAnyOrder(
                        "member_db",
                        "product_db",
                        "order_db",
                        "payment_db",
                        "wallet_db",
                        "settlement_db");
    }
}
