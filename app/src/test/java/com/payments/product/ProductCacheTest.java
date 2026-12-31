package com.payments.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class ProductCacheTest extends AbstractIntegrationTest {

    @Autowired ProductQueryService query;
    @Autowired ProductService products;
    @Autowired LettuceConnectionFactory redis;
    @MockitoSpyBean ProductRepository repository;

    long id;

    @BeforeEach
    void book() {
        id = products.register(BookFixture.book()).id();
        clearInvocations(repository);
    }

    @Test
    void 두_번째부터는_DB를_읽지_않는다() {
        query.get(id);
        query.get(id);

        verify(repository, times(1)).findById(id);
    }

    @Test
    void 오십_명이_동시에_열어도_DB는_한_번만_읽는다() throws Exception {
        assertThat(Concurrent.run(50, i -> query.get(id))).isEmpty();

        verify(repository, times(1)).findById(id);
    }

    @Test
    void 대여를_중지하면_바로_보인다() {
        query.get(id);
        products.stopRental(id);

        assertThat(query.get(id).status()).isEqualTo("STOPPED");
    }

    @Test
    void Redis가_꺼져도_책은_보인다() {
        redis.stop();
        try {
            assertThat(query.get(id).title()).isEqualTo("Frog and Toad");
        } finally {
            redis.start();
        }
    }
}
