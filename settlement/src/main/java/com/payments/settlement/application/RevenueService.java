package com.payments.settlement.application;

import com.payments.settlement.domain.RevenueTransaction;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RevenueService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final RevenueRepository revenue;
    private final ClosingRepository closing;

    public RevenueService(RevenueRepository revenue, ClosingRepository closing) {
        this.revenue = revenue;
        this.closing = closing;
    }

    // 그날이 이미 확정됐으면 아직 열려 있는 다음 날에 넣는다.
    private LocalDate openDate(Instant occurredAt) {
        LocalDate date = LocalDate.ofInstant(occurredAt, SEOUL);
        while (closing.isConfirmed(date)) {
            date = date.plusDays(1);
        }
        return date;
    }

    /** 새 트랜잭션에서 저장한다. 매출 기록이 실패해도 이미 끝난 결제는 그대로다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(List<RevenueTransaction> transactions) {
        transactions.forEach(tx -> revenue.add(tx, openDate(tx.occurredAt())));
    }
}
