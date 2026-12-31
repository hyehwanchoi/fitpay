package com.payments.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.order.application.DropService;
import com.payments.order.application.OrderService;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import com.payments.support.TestData;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class DropTest extends AbstractIntegrationTest {

    @Autowired OrderService orders;
    @Autowired DropService drops;
    @Autowired TestData data;
    @MockitoSpyBean StringRedisTemplate redis;

    @Test
    void 다섯_명만_들어가고_권수도_정확하다() throws Exception {
        long book = data.book(5);
        drops.open(book);
        long[] members = LongStream.range(0, 50).map(i -> data.member()).toArray();

        var failures = Concurrent.run(50, i -> orders.create(members[i], List.of(book)));

        assertThat(failures)
                .hasSize(45)
                .extracting("errorCode")
                .containsOnly(ErrorCode.PRODUCT_OUT_OF_STOCK);
        assertThat(data.available(book)).isZero();
    }

    @Test
    void 한_사람이_두_번_눌러도_한_권이다() throws Exception {
        long book = data.book(5);
        drops.open(book);
        long member = data.member();

        assertThat(Concurrent.run(3, i -> orders.create(member, List.of(book)))).hasSize(2);
        assertThat(data.available(book)).isEqualTo(4);
    }

    @Test
    void 취소하면_다음_사람이_들어올_수_있다() {
        long book = data.book(1);
        drops.open(book);
        long first = data.member();
        String orderNo = orders.create(first, List.of(book)).orderNo();
        orders.cancel(first, orderNo);

        assertThatCode(() -> orders.create(data.member(), List.of(book)))
                .doesNotThrowAnyException();
    }

    @Test
    void DB에서_실패하면_자리도_돌려놓는다() {
        long book = data.book(1);
        drops.open(book);
        long soldOut = data.book(0);
        assertThatThrownBy(() -> orders.create(data.member(), List.of(book, soldOut)))
                .isInstanceOf(BusinessException.class);

        assertThatCode(() -> orders.create(data.member(), List.of(book)))
                .doesNotThrowAnyException();
    }

    @Test
    void Redis가_멈추면_선착순만_막히고_일반_대여는_된다() {
        long drop = data.book(1);
        drops.open(drop);
        long normal = data.book(1);
        doThrow(new RedisConnectionFailureException("멈춤"))
                .when(redis)
                .execute(any(RedisScript.class), anyList(), any(Object[].class));

        assertThatThrownBy(() -> orders.create(data.member(), List.of(drop)))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DROP_UNAVAILABLE);
        assertThatCode(() -> orders.create(data.member(), List.of(normal)))
                .doesNotThrowAnyException();
    }
}
