package com.payments.settlement.application;

import com.payments.settlement.domain.RevenueTransaction;
import java.time.LocalDate;

public interface RevenueRepository {

    /** 이미 있는 줄은 조용히 건너뛴다. */
    void add(RevenueTransaction tx, LocalDate closingDate);
}
