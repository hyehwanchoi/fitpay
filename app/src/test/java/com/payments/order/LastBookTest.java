package com.payments.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.common.ErrorCode;
import com.payments.order.application.OrderService;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import com.payments.support.TestData;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LastBookTest extends AbstractIntegrationTest {

    @Autowired OrderService orders;
    @Autowired TestData data;

    @Test
    void 한_명만_빌리고_아홉_명은_거절된다() throws Exception {
        long book = data.book(1);
        long[] members = LongStream.range(0, 10).map(i -> data.member()).toArray();

        List<Throwable> failures =
                Concurrent.run(10, i -> orders.create(members[i], List.of(book)));

        assertThat(failures)
                .hasSize(9)
                .extracting("errorCode")
                .containsOnly(ErrorCode.PRODUCT_OUT_OF_STOCK);
        assertThat(data.available(book)).isZero();
    }
}
