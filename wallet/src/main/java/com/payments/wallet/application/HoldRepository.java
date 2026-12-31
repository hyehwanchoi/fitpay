package com.payments.wallet.application;

import com.payments.common.Money;
import java.util.Optional;

public interface HoldRepository {

    Optional<Hold> find(long orderLineId);

    void insert(Hold hold);

    /** 묶여 있을 때만 정리한다. 이미 정리했으면 false. */
    boolean settle(long orderLineId, Money forfeited);

    record Hold(long orderLineId, long memberId, Money amount) {}
}
