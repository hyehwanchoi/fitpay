package com.payments.payment.adapter;

import com.payments.payment.application.PgResult;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** PG 호출 기록. 트랜잭션 밖에서 불리므로 바로 저장된다. 실패해도 결제를 막지 않는다. */
@Component
public class PgApiLogWriter {

    private static final Logger log = LoggerFactory.getLogger(PgApiLogWriter.class);

    private final JdbcClient jdbc;

    public PgApiLogWriter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void write(String paymentKey, String api, Integer httpStatus, PgResult result, long latencyMs) {
        try {
            jdbc.sql(
                            """
                            INSERT INTO payment_db.pg_api_log (payment_key, api, http_status, result, pg_code,
                                latency_ms, trace_id)
                            VALUES (?, ?, ?, ?, ?, ?, ?)
                            """)
                    .params(
                            Arrays.asList(
                                    paymentKey,
                                    api,
                                    httpStatus,
                                    result.outcome().name(),
                                    result.code(),
                                    latencyMs,
                                    MDC.get("traceId")))
                    .update();
        } catch (DataAccessException e) {
            log.atWarn()
                    .addKeyValue("event.action", "pg.log_failed")
                    .setCause(e)
                    .log("pg.log_failed");
        }
    }
}
