package com.payments.settlement.domain;

import com.payments.common.Money;
import java.time.Instant;

public record RevenueTransaction(
        String sourceTxId, long orderLineId, RevenueType type, Money amount, Instant occurredAt) {}
