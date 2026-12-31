package com.payments.order.domain;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 대여 신청. 상태는 이 클래스의 메서드로만 바뀐다. */
public class Order {

    public static final Duration PAYMENT_LIMIT = Duration.ofMinutes(10);
    private static final int MAX_BOOKS = 5;

    private final Long id;
    private final String orderNo;
    private final long memberId;
    private final List<OrderLine> lines;
    private final Instant expiresAt;
    private OrderStatus status;
    private final List<StatusChange> changes = new ArrayList<>();

    /** 저장소가 읽어 올 때 쓴다. 새로 만들 때는 create를 쓴다. */
    public Order(
            Long id,
            String orderNo,
            long memberId,
            OrderStatus status,
            List<OrderLine> lines,
            Instant expiresAt) {
        this.id = id;
        this.orderNo = orderNo;
        this.memberId = memberId;
        this.status = status;
        this.lines = List.copyOf(lines);
        this.expiresAt = expiresAt;
    }

    public static Order create(String orderNo, long memberId, List<OrderLine> lines, Instant now) {
        if (lines.isEmpty() || lines.size() > MAX_BOOKS) {
            throw new BusinessException(
                    ErrorCode.INVALID_INPUT, "책은 1권부터 " + MAX_BOOKS + "권까지 신청할 수 있습니다");
        }
        if (lines.stream().map(OrderLine::productId).distinct().count() != lines.size()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "같은 책을 두 번 담을 수 없습니다");
        }
        return new Order(
                null, orderNo, memberId, OrderStatus.CREATED, lines, now.plus(PAYMENT_LIMIT));
    }

    public void startPayment() {
        changeTo(OrderStatus.PAYMENT_PENDING, "PAYMENT_START");
    }

    public void markPaid() {
        changeTo(OrderStatus.PAID, "PAYMENT_DONE");
        lines.forEach(line -> changes.add(line.changeTo(RentalStatus.PAID, "PAYMENT_DONE")));
    }

    public void markPaymentFailed(String reason) {
        changeTo(OrderStatus.PAYMENT_FAILED, reason);
    }

    public void cancel(String reason) {
        changeTo(OrderStatus.CANCELED, reason);
        lines.forEach(line -> changes.add(line.changeTo(RentalStatus.CANCELED, reason)));
    }

    public void expire() {
        changeTo(OrderStatus.EXPIRED, "PAYMENT_TIMEOUT");
        lines.forEach(line -> changes.add(line.changeTo(RentalStatus.CANCELED, "PAYMENT_TIMEOUT")));
    }

    public void ship(long lineId, String trackingNo) {
        changes.add(line(lineId).changeTo(RentalStatus.SHIPPED, "SHIP"));
        line(lineId).shipped(trackingNo);
    }

    public void deliver(long lineId, LocalDate today) {
        changes.add(line(lineId).changeTo(RentalStatus.RENTED, "DELIVER"));
        line(lineId).deliveredOn(today);
    }

    public void overdue(long lineId) {
        changes.add(line(lineId).changeTo(RentalStatus.OVERDUE, "OVERDUE"));
    }

    public void lose(long lineId) {
        changes.add(line(lineId).changeTo(RentalStatus.LOST, "OVERDUE_30_DAYS"));
    }

    public void receive(long lineId) {
        changes.add(line(lineId).changeTo(RentalStatus.RETURNED, "RECEIVE"));
    }

    /** 검수 결과는 CLOSED, DAMAGED, LOST 가운데 하나다. */
    public OrderLine inspect(long lineId, RentalStatus result) {
        OrderLine line = line(lineId);
        if (line.status() != RentalStatus.RETURNED) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE_TRANSITION, "반납 도착을 먼저 처리해 주세요");
        }
        changes.add(line.changeTo(result, "INSPECT"));
        return line;
    }

    public OrderLine line(long lineId) {
        return lines.stream()
                .filter(l -> l.id() == lineId)
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    }

    private void changeTo(OrderStatus to, String reason) {
        if (!status.canGoTo(to)) {
            throw new BusinessException(
                    ErrorCode.ILLEGAL_STATE_TRANSITION,
                    "신청 상태를 " + status + "에서 " + to + "(으)로 바꿀 수 없습니다");
        }
        changes.add(new StatusChange(null, status.name(), to.name(), reason));
        status = to;
    }

    public Money totalRentalFee() {
        return lines.stream().map(OrderLine::rentalFee).reduce(Money.zero(), Money::plus);
    }

    public Money totalDeposit() {
        return lines.stream().map(OrderLine::deposit).reduce(Money.zero(), Money::plus);
    }

    public Long id() {
        return id;
    }

    public String orderNo() {
        return orderNo;
    }

    public long memberId() {
        return memberId;
    }

    public OrderStatus status() {
        return status;
    }

    public List<OrderLine> lines() {
        return lines;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public List<StatusChange> changes() {
        return List.copyOf(changes);
    }
}
