package com.payments.messaging;

import java.time.Instant;

/** 모든 이벤트의 겉봉투. 내용은 payload에 JSON으로 들어 있다. */
public record EventEnvelope(
        String eventId,
        String type,
        Instant occurredAt,
        String traceId,
        String spanId,
        String payload) {}
