package com.payments.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.BusinessException;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class JoinConcurrencyTest extends AbstractIntegrationTest {

    @Autowired MemberService service;
    @Autowired JdbcClient jdbc;

    @Test
    void 동시에_가입해도_한_명만_성공한다() throws Exception {
        String email = UUID.randomUUID() + "@book.com";

        List<Throwable> failures =
                Concurrent.run(
                        10,
                        i ->
                                service.join(
                                        new MemberService.JoinCommand(
                                                email, "password1!", "김책", 2)));

        assertThat(failures)
                .hasSize(9)
                .allSatisfy(e -> assertThat(e).isInstanceOf(BusinessException.class));
        assertThat(
                        jdbc.sql("SELECT COUNT(*) FROM member_db.member WHERE email = ?")
                                .param(email)
                                .query(Integer.class)
                                .single())
                .isEqualTo(1);
    }
}
