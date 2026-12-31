package com.payments.order.application;

import com.payments.common.Money;
import java.time.Instant;
import java.util.List;

/** 대여로 돈을 벌었거나 돌려줬다고 알린다. */
public interface RevenuePort {

    void publish(List<Revenue> revenues);

    record Revenue(
            String sourceTxId, long orderLineId, String type, Money amount, Instant occurredAt) {}
}
