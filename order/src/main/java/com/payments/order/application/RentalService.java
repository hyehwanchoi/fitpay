package com.payments.order.application;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.order.domain.Order;
import com.payments.order.domain.OrderLine;
import com.payments.order.domain.RentalStatus;
import com.payments.order.domain.ReturnMethod;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 책이 나가고 돌아오는 일. 학원 직원이 쓴다. */
@Service
@Transactional
public class RentalService {

    private static final Logger log = LoggerFactory.getLogger(RentalService.class);

    private final OrderRepository orders;
    private final ProductPort products;
    private final DepositPort deposits;
    private final RevenuePort revenue;
    private final LateFeeRepository lateFees;
    private final Clock clock;

    public RentalService(
            OrderRepository orders,
            ProductPort products,
            DepositPort deposits,
            RevenuePort revenue,
            LateFeeRepository lateFees,
            Clock clock) {
        this.orders = orders;
        this.products = products;
        this.deposits = deposits;
        this.revenue = revenue;
        this.lateFees = lateFees;
        this.clock = clock;
    }

    public void ship(long lineId, String trackingNo) {
        change(lineId, "rental.shipped", order -> order.ship(lineId, trackingNo));
    }

    public void deliver(long lineId) {
        change(lineId, "rental.delivered", order -> order.deliver(lineId, LocalDate.now(clock)));
    }

    public void receive(long lineId) {
        change(lineId, "rental.received", order -> order.receive(lineId));
    }

    /** 검수하고 보증금을 정리한다. 정상일 때만 책을 다시 빌려줄 수 있다. */
    public void inspect(long lineId, RentalStatus result, Money forfeit) {
        Order order = change(lineId, "rental.inspected", o -> o.inspect(lineId, result));
        OrderLine line = order.line(lineId);
        Money lateFee = result == RentalStatus.LOST ? Money.zero() : lateFees.total(lineId);
        Money room = line.deposit().minus(lateFee);
        Money damage =
                result == RentalStatus.LOST || !room.isGreaterThanOrEqual(forfeit) ? room : forfeit;
        deposits.settle(lineId, lateFee.plus(damage));
        publish(lineId, "LATE_FEE", lateFee);
        publish(lineId, "DEPOSIT_FORFEIT", damage);
        if (result == RentalStatus.CLOSED) {
            products.release(line.productId());
        }
    }

    private void publish(long lineId, String type, Money amount) {
        if (!amount.equals(Money.zero())) {
            revenue.publish(
                    List.of(
                            new RevenuePort.Revenue(
                                    "INSPECT-" + lineId, lineId, type, amount, clock.instant())));
        }
    }

    public void requestReturn(long memberId, String orderNo, long lineId, ReturnMethod method) {
        Order order =
                orders.find(orderNo)
                        .filter(o -> o.memberId() == memberId)
                        .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        RentalStatus status = order.line(lineId).status();
        if (status != RentalStatus.RENTED && status != RentalStatus.OVERDUE) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE_TRANSITION, "대여 중인 책만 반납할 수 있습니다");
        }
        orders.saveReturnMethod(lineId, method);
    }

    private Order change(long lineId, String action, Consumer<Order> work) {
        Order order =
                orders.findByLine(lineId)
                        .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        work.accept(order);
        orders.saveChanges(order);
        log.atInfo()
                .addKeyValue("event.action", action)
                .addKeyValue("orderNo", order.orderNo())
                .addKeyValue("orderLineId", lineId)
                .addKeyValue("accent.status.to", order.line(lineId).status().name())
                .log(action);
        return order;
    }
}
