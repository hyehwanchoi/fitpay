package com.payments.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.order.application.OrderService;
import com.payments.order.domain.Order;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.TestData;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class OrderServiceTest extends AbstractIntegrationTest {

    @Autowired OrderService orders;
    @Autowired TestData data;

    @Test
    void 신청하면_권수가_줄고_취소하면_돌아온다() {
        long member = data.member();
        long book = data.book(3);

        Order order = orders.create(member, List.of(book));
        assertThat(data.available(book)).isEqualTo(2);

        orders.cancel(member, order.orderNo());
        assertThat(data.available(book)).isEqualTo(3);
    }

    @Test
    void 두_번_취소해도_권수는_한_번만_돌아온다() {
        long member = data.member();
        long book = data.book(3);
        String orderNo = orders.create(member, List.of(book)).orderNo();
        orders.cancel(member, orderNo);

        assertThatThrownBy(() -> orders.cancel(member, orderNo))
                .isInstanceOf(BusinessException.class);
        assertThat(data.available(book)).isEqualTo(3);
    }

    @Test
    void 한_권이라도_없으면_아무것도_줄지_않는다() {
        long book = data.book(1);
        long soldOut = data.book(0);

        assertThatThrownBy(() -> orders.create(data.member(), List.of(book, soldOut)))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PRODUCT_OUT_OF_STOCK);
        assertThat(data.available(book)).isEqualTo(1);
    }

    @Test
    void 이미_빌리는_책은_또_신청할_수_없다() {
        long member = data.member();
        long book = data.book(3);
        orders.create(member, List.of(book));

        assertThatThrownBy(() -> orders.create(member, List.of(book)))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ORDER_ALREADY_RENTING);
    }

    @Test
    void 남의_신청은_없는_것처럼_보인다() {
        String orderNo = orders.create(data.member(), List.of(data.book(1))).orderNo();

        assertThatThrownBy(() -> orders.get(data.member(), orderNo))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ORDER_NOT_FOUND);
    }

    @Test
    void 탈퇴한_회원은_신청할_수_없다() {
        long member = data.newMember();
        data.withdraw(member);

        assertThatThrownBy(() -> orders.create(member, List.of(data.book(1))))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MEMBER_NOT_ACTIVE);
    }
}
