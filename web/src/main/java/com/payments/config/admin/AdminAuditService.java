package com.payments.config.admin;

import com.payments.common.AdminAudit;
import java.util.Arrays;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** 관리자 처리와 감사 기록을 한 트랜잭션으로 묶는다. */
@Service
public class AdminAuditService implements AdminAudit {

    private static final Logger log = LoggerFactory.getLogger(AdminAuditService.class);

    private final JdbcClient jdbc;
    private final ObjectMapper json;
    private final String table;

    public AdminAuditService(
            JdbcClient jdbc, ObjectMapper json, @Value("${idempotency.schema}") String schema) {
        this.jdbc = jdbc;
        this.json = json;
        this.table = schema + ".admin_audit_log";
    }

    @Override
    @Transactional
    public void run(Action action, Supplier<Object> look, Runnable work) {
        String before = json.writeValueAsString(look.get());
        work.run();
        String after = json.writeValueAsString(look.get());
        jdbc.sql(
                        "INSERT INTO "
                                + table
                                + " (admin_id, action, target, reason, before_json, after_json,"
                                + " trace_id) VALUES (?, ?, ?, ?, ?, ?, ?)")
                .params(
                        Arrays.asList(
                                action.adminId(),
                                action.name(),
                                action.target(),
                                action.reason(),
                                before,
                                after,
                                MDC.get("traceId")))
                .update();
        log.atInfo()
                .addKeyValue("event.action", "admin.action")
                .addKeyValue("admin.action", action.name())
                .addKeyValue("admin.target", action.target())
                .log("admin.action");
    }
}
