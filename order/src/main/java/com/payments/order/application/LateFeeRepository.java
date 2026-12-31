package com.payments.order.application;

import com.payments.common.Money;
import java.time.LocalDate;

public interface LateFeeRepository {

    Money total(long lineId);

    /** 그날 연체료를 적는다. 이미 적혀 있으면 아무 일도 하지 않는다. */
    void accrue(long lineId, LocalDate date, Money amount);

    void waive(long lineId, String waiveId, Money amount, String reason);
}
