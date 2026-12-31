package com.payments.order.application;

import com.payments.common.Money;

/** 신청이 지갑에게 보증금을 부탁한다. */
public interface DepositPort {

    void hold(long memberId, long orderLineId, Money amount);

    /** forfeit만큼 가져가고 나머지는 돌려준다. */
    void settle(long orderLineId, Money forfeit);
}
