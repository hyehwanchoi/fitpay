package com.payments.common;

import org.slf4j.MDC;

/** try 안에서만 로그에 값을 붙인다. 예: try (var ignored = LogContext.with("orderNo", no)) { ... } */
public final class LogContext implements AutoCloseable {

    private final String key;
    private final String previous;

    private LogContext(String key, String value) {
        this.key = key;
        this.previous = MDC.get(key);
        MDC.put(key, value);
    }

    public static LogContext with(String key, Object value) {
        return new LogContext(key, String.valueOf(value));
    }

    @Override
    public void close() {
        if (previous == null) {
            MDC.remove(key);
        } else {
            MDC.put(key, previous);
        }
    }
}
