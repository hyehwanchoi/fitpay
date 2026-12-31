package com.payments.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.order.application.RentalService;
import com.payments.order.domain.OrderLine;
import com.payments.order.domain.RentalStatus;
import com.payments.order.domain.ReturnMethod;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import com.payments.support.TestData;
import com.payments.wallet.application.WalletService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RentalServiceTest extends AbstractIntegrationTest {

    @Autowired RentalService rentals;
    @Autowired OrderService orders;
    @Autowired ApprovePaymentService approve;
    @Autowired WalletService wallets;
    @Autowired TestData data;

    long member;
    long book;
    String orderNo;
    long lineId;

    @BeforeEach
    void paid() {
        member = data.member();
        book = data.book(3);
        orderNo = orders.create(member, List.of(book)).orderNo();
        approve.approve(
                new ApprovePaymentService.Command(
                        member, "pk-" + UUID.randomUUID(), orderNo, Money.of(2000)));
        lineId = line().id();
    }

    OrderLine line() {
        return orders.get(member, orderNo).lines().getFirst();
    }

    void returned() {
        rentals.ship(lineId, "TRACK-" + lineId);
        rentals.deliver(lineId);
        rentals.receive(lineId);
    }

    @Test
    void 결제하면_보증금이_묶인다() {
        assertThat(wallets.get(member).held()).isEqualTo(Money.of(10_000));
    }

    @Test
    void 배송이_끝난_날부터_14일을_센다() {
        rentals.ship(lineId, "TRACK-" + lineId);
        rentals.deliver(lineId);

        assertThat(line().status()).isEqualTo(RentalStatus.RENTED);
        assertThat(line().dueDate()).isEqualTo(LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(14));
    }

    @Test
    void 검수가_정상이면_보증금과_책이_모두_돌아온다() {
        returned();
        rentals.inspect(lineId, RentalStatus.CLOSED, Money.zero());

        assertThat(wallets.get(member).held()).isEqualTo(Money.zero());
        assertThat(wallets.get(member).balance()).isEqualTo(Money.of(100_000));
        assertThat(data.available(book)).isEqualTo(3);
    }

    @Test
    void 파손이면_일부를_빼고_책은_돌아오지_않는다() {
        returned();
        rentals.inspect(lineId, RentalStatus.DAMAGED, Money.of(4_000));

        assertThat(wallets.get(member).balance()).isEqualTo(Money.of(96_000));
        assertThat(data.available(book)).isEqualTo(2);
    }

    @Test
    void 검수_버튼을_동시에_눌러도_한_번만_풀린다() throws Exception {
        returned();

        assertThat(
                        Concurrent.run(
                                5, i -> rentals.inspect(lineId, RentalStatus.CLOSED, Money.zero())))
                .hasSize(4);
        assertThat(data.available(book)).isEqualTo(3);
    }

    @Test
    void 출고와_취소가_동시에_오면_하나만_된다() throws Exception {
        var failures =
                Concurrent.run(
                        2,
                        i -> {
                            if (i == 0) {
                                rentals.ship(lineId, "TRACK-" + lineId);
                            } else {
                                orders.cancelPaid(member, orderNo);
                            }
                        });

        assertThat(failures).hasSize(1);
        assertThat(line().status()).isIn(RentalStatus.SHIPPED, RentalStatus.CANCELED);
    }

    @Test
    void 두_번_출고할_수_없다() {
        rentals.ship(lineId, "TRACK-" + lineId);

        assertThatThrownBy(() -> rentals.ship(lineId, "TRACK-2"))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ILLEGAL_STATE_TRANSITION);
    }

    @Test
    void 반납_방법을_고를_수_있다() {
        rentals.ship(lineId, "TRACK-" + lineId);
        assertThatThrownBy(() -> rentals.requestReturn(member, orderNo, lineId, ReturnMethod.VISIT))
                .isInstanceOf(BusinessException.class);

        rentals.deliver(lineId);
        assertThatCode(() -> rentals.requestReturn(member, orderNo, lineId, ReturnMethod.VISIT))
                .doesNotThrowAnyException();
    }
}
