package com.payments.support;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.LoggerFactory;

/** try 안에서 찍힌 로그를 모은다. 예: try (var logs = new LogCapture()) { ... } */
public class LogCapture implements AutoCloseable {

    private final Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    public LogCapture() {
        appender.start();
        root.addAppender(appender);
    }

    /** 이름이 같은 로그들. 붙인 값과 메모(MDC)를 한 지도로 합친다. */
    public List<Map<String, String>> events(String action) {
        return List.copyOf(appender.list).stream()
                .filter(e -> e.getMessage().equals(action))
                .map(LogCapture::fields)
                .toList();
    }

    private static Map<String, String> fields(ILoggingEvent event) {
        Map<String, String> fields = new HashMap<>(event.getMDCPropertyMap());
        if (event.getKeyValuePairs() != null) {
            event.getKeyValuePairs().forEach(kv -> fields.put(kv.key, String.valueOf(kv.value)));
        }
        return fields;
    }

    @Override
    public void close() {
        root.detachAppender(appender);
    }
}
