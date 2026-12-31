package com.payments.settlement.application;

import com.payments.settlement.domain.DailyRevenue;
import com.payments.settlement.domain.RevenueType;
import java.time.LocalDate;
import java.util.List;

public interface ClosingRepository {

    /** 그날의 결과를 0에서 다시 시작한다. */
    void reset(LocalDate date);

    /** 모두 더해지거나 하나도 안 더해진다. 그래서 실패하면 다시 불러도 된다. */
    void add(LocalDate date, List<Sum> sums);

    record Sum(RevenueType type, long count, long amount) {}

    void saveVat(DailyRevenue revenue);

    List<DailyRevenue> find(LocalDate date);

    boolean isConfirmed(LocalDate date);

    /** 원천 거래 건수와 마감한 건수가 같을 때만 잠근다. 다르면 false. */
    boolean confirm(LocalDate date);
}
