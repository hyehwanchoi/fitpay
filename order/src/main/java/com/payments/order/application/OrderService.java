package com.payments.order.application;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.order.domain.Order;
import com.payments.order.domain.OrderLine;
import com.payments.order.domain.OrderStatus;
import java.time.Clock;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Transactional
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orders;
    private final ProductPort products;
    private final MemberPort members;
    private final DepositPort deposits;
    private final DropGatePort gate;
    private final RevenuePort revenue;
    private final Clock clock;
    private final TransactionTemplate tx;

    public OrderService(
            OrderRepository orders,
            ProductPort products,
            MemberPort members,
            DepositPort deposits,
            DropGatePort gate,
            RevenuePort revenue,
            Clock clock,
            TransactionTemplate tx) {
        this.orders = orders;
        this.products = products;
        this.members = members;
        this.deposits = deposits;
        this.gate = gate;
        this.revenue = revenue;
        this.clock = clock;
        this.tx = tx;
    }

    public Order create(long memberId, List<Long> productIds) {
        members.requireActive(memberId);
        if (!Collections.disjoint(orders.activeProductIds(memberId), productIds)) {
            throw new BusinessException(ErrorCode.ORDER_ALREADY_RENTING);
        }
        // 늘 번호 순서로 잡는다. 두 사람이 서로 반대 순서로 잡으면 영원히 기다릴 수 있다(데드락).
        List<OrderLine> lines =
                productIds.stream().sorted().map(id -> reserve(memberId, id)).toList();
        Order order =
                orders.insert(
                        Order.create("O-" + UUID.randomUUID(), memberId, lines, clock.instant()));
        logEvent("order.created", order);
        return order;
    }

    private OrderLine reserve(long memberId, long productId) {
        ProductPort.BookSnapshot book = products.load(productId);
        if (book.dropOpen()) {
            gate.enter(productId, memberId);
        }
        products.reserve(productId);
        return OrderLine.request(book.productId(), book.title(), book.rentalFee(), book.deposit());
    }

    public Order cancel(long memberId, String orderNo) {
        Order order = get(memberId, orderNo);
        if (order.status() == OrderStatus.PAID) {
            throw new BusinessException(
                    ErrorCode.ILLEGAL_STATE_TRANSITION, "결제한 신청은 결제 취소로 취소해 주세요");
        }
        return cancel(order);
    }

    public Order cancelPaid(long memberId, String orderNo) {
        Order order = cancel(get(memberId, orderNo));
        publishRevenue(order, "RENTAL_CANCEL");
        return order;
    }

    private void publishRevenue(Order order, String type) {
        revenue.publish(
                order.lines().stream()
                        .map(
                                l ->
                                        new RevenuePort.Revenue(
                                                order.orderNo(),
                                                l.id(),
                                                type,
                                                l.rentalFee(),
                                                clock.instant()))
                        .toList());
    }

    /** 결제 시간이 지난 신청을 정리한다. 한 건이 실패하면 다음 차례에 다시 한다. */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void expireOverdue() {
        for (String orderNo : orders.findOverdue(clock.instant(), 100)) {
            try {
                tx.executeWithoutResult(
                        s -> {
                            Order order = orders.find(orderNo).orElseThrow();
                            order.expire();
                            giveBack(order);
                            logEvent("order.expired", order);
                        });
            } catch (BusinessException e) {
                log.info("그사이 취소되거나 결제를 시작한 신청 {}", orderNo);
            }
        }
    }

    private Order cancel(Order order) {
        order.cancel("MEMBER_CANCEL");
        giveBack(order);
        logEvent("order.canceled", order);
        return order;
    }

    // 상태를 바꾸는 데 성공한 요청만 책과 보증금을 돌려놓는다.
    private void giveBack(Order order) {
        orders.saveChanges(order); // 여기를 통과한 요청만 권수를 돌려놓는다.
        order.lines()
                .forEach(
                        line -> {
                            products.release(line.productId());
                            gate.leave(line.productId(), order.memberId());
                            deposits.settle(line.id(), Money.zero());
                        });
    }

    public Money startPayment(long memberId, String orderNo) {
        Order order = get(memberId, orderNo);
        if (clock.instant().isAfter(order.expiresAt())) {
            throw new BusinessException(ErrorCode.ORDER_EXPIRED);
        }
        order.startPayment();
        orders.saveChanges(order);
        order.lines().forEach(line -> deposits.hold(memberId, line.id(), line.deposit()));
        return order.totalRentalFee();
    }

    public void markPaid(String orderNo) {
        Order order = orders.find(orderNo).orElseThrow();
        order.markPaid();
        orders.saveChanges(order);
        publishRevenue(order, "RENTAL_FEE");
        logEvent("order.paid", order);
    }

    public void markPaymentFailed(String orderNo, String reason) {
        Order order = orders.find(orderNo).orElseThrow();
        order.markPaymentFailed(reason);
        orders.saveChanges(order);
    }

    private static void logEvent(String action, Order order) {
        log.atInfo()
                .addKeyValue("event.action", action)
                .addKeyValue("orderNo", order.orderNo())
                .addKeyValue("accent.amount", order.totalRentalFee().amount())
                .addKeyValue("accent.status.to", order.status().name())
                .log(action);
    }

    @Transactional(readOnly = true)
    public Order get(long memberId, String orderNo) {
        return orders.find(orderNo)
                .filter(o -> o.memberId() == memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public boolean hasActiveOrder(long memberId) {
        return !orders.activeProductIds(memberId).isEmpty();
    }

    @Transactional(readOnly = true)
    public List<Order> list(long memberId) {
        return orders.findByMember(memberId);
    }
}
