package com.payments.config.idempotency;

import java.util.Arrays;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 멱등 기록을 저장한다. 업무 트랜잭션과 따로, 부를 때마다 바로 저장된다. */
@Component
class IdempotencyStore {

    private final JdbcClient jdbc;
    private final String table;

    IdempotencyStore(JdbcClient jdbc, @Value("${idempotency.schema}") String schema) {
        this.jdbc = jdbc;
        this.table = schema + ".idempotency_record";
    }

    /** 내가 처음이면 비어 있고, 아니면 먼저 온 요청의 기록. */
    Optional<Saved> begin(long memberId, String key, String hash) {
        try {
            jdbc.sql(
                            "INSERT INTO "
                                    + table
                                    + " (member_id, idem_key, request_hash, status) VALUES (?, ?,"
                                    + " ?, 'IN_PROGRESS')")
                    .params(memberId, key, hash)
                    .update();
            return Optional.empty();
        } catch (DuplicateKeyException e) {
            return jdbc.sql(
                            "SELECT request_hash, status, response, error_code FROM "
                                    + table
                                    + " WHERE member_id = ? AND idem_key = ?")
                    .params(memberId, key)
                    .query(Saved.class)
                    .optional();
        }
    }

    void complete(long memberId, String key, String response, String errorCode) {
        jdbc.sql(
                        "UPDATE "
                                + table
                                + " SET status = 'COMPLETED', response = ?, error_code = ? WHERE"
                                + " member_id = ? AND idem_key = ?")
                .params(Arrays.asList(response, errorCode, memberId, key))
                .update();
    }

    void remove(long memberId, String key) {
        jdbc.sql("DELETE FROM " + table + " WHERE member_id = ? AND idem_key = ?")
                .params(memberId, key)
                .update();
    }

    /** 하루 지난 기록을 천 개씩 나눠 지운다. */
    @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Seoul")
    void removeOld() {
        int deleted;
        do {
            deleted =
                    jdbc.sql(
                                    "DELETE FROM "
                                            + table
                                            + " WHERE created_at < NOW(6) - INTERVAL 1 DAY LIMIT"
                                            + " 1000")
                            .update();
        } while (deleted == 1000);
    }

    record Saved(String requestHash, String status, String response, String errorCode) {}
}
