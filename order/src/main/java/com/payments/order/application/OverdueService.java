package com.payments.order.application;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.order.domain.Order;
import com.payments.order.domain.OrderLine;
import com.payments.order.domain.OverdueCalculator;
import com.payments.order.domain.RentalStatus;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 책 한 권의 하루치 연체를 처리한다. 한 권마다 트랜잭션이 따로다. */
@Service
public class OverdueService {

    private static final Logger log = LoggerFactory.getLogger(OverdueService.class);

    private final OrderRepository orders;
    private final LateFeeRepository lateFees;
    private final DepositPort deposits;
    private final RevenuePort revenue;
    private final Clock clock;

    public OverdueService(
            OrderRepository orders,
            LateFeeRepository lateFees,
            DepositPort deposits,
            RevenuePort revenue,
            Clock clock) {
        this.orders = orders;
        this.lateFees = lateFees;
        this.deposits = deposits;
        this.revenue = revenue;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void process(long lineId, LocalDate today) {
        Order order = orders.findByLine(lineId).orElseThrow();
        OrderLine line = order.line(lineId);
        if (line.status() != RentalStatus.RENTED && line.status() != RentalStatus.OVERDUE) {
            return; // 목록을 읽은 뒤에 반납됐다.
        }
        var result =
                OverdueCalculator.judge(
                        line.dueDate(), today, lateFees.total(lineId), line.deposit());
        if (line.status() == RentalStatus.RENTED
                && (result.lost() || !result.fee().equals(Money.zero()))) {
            order.overdue(lineId);
        }
        if (result.lost()) {
            order.lose(lineId);
        }
        orders.saveChanges(order);
        if (result.lost()) {
            deposits.settle(lineId, line.deposit());
            revenue.publish(
                    List.of(
                            new RevenuePort.Revenue(
                                    "OVERDUE-" + lineId,
                                    lineId,
                                    "DEPOSIT_FORFEIT",
                                    line.deposit(),
                                    clock.instant())));
        } else if (!result.fee().equals(Money.zero())) {
            lateFees.accrue(lineId, today, result.fee());
        }
        logEvent(result.lost() ? "rental.lost" : "rental.overdue", order, lineId, result.fee());
    }

    @Transactional(readOnly = true)
    public Money lateFee(long lineId) {
        return lateFees.total(lineId);
    }

    /** 붙은 연체료보다 많이 깎을 수 없다. */
    @Transactional
    public void waive(long lineId, Money amount, String reason) {
        if (!lateFees.total(lineId).isGreaterThanOrEqual(amount)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "붙은 연체료보다 많이 깎을 수 없습니다");
        }
        lateFees.waive(lineId, UUID.randomUUID().toString(), amount, reason);
    }

    private static void logEvent(String action, Order order, long lineId, Money fee) {
        log.atInfo()
                .addKeyValue("event.action", action)
                .addKeyValue("orderNo", order.orderNo())
                .addKeyValue("orderLineId", lineId)
                .addKeyValue("accent.amount", fee.amount())
                .log(action);
    }
}
