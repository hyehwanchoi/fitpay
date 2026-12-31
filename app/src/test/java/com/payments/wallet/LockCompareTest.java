package com.payments.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.redisson.Redisson;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

class LockCompareTest extends AbstractIntegrationTest {

    static final int REQUESTS = 100;

    @Autowired JdbcClient jdbc;
    @Autowired TransactionTemplate tx;

    @Value("${spring.data.redis.host}")
    String redisHost;

    @Value("${spring.data.redis.port}")
    int redisPort;

    long member = ThreadLocalRandom.current().nextLong(1_000_000_000, 2_000_000_000);

    @BeforeEach
    void wallet() {
        jdbc.sql("INSERT INTO wallet_db.wallet (member_id, balance) VALUES (?, 10000)")
                .param(member)
                .update();
    }

    @Test
    void 잠그고_읽기() throws Exception {
        measure(
                "FOR UPDATE",
                () ->
                        tx.executeWithoutResult(
                                s -> {
                                    long balance = balance(" FOR UPDATE");
                                    save(balance - 100);
                                }));
    }

    @Test
    void 조건을_건_UPDATE() throws Exception {
        measure(
                "조건부 UPDATE",
                () -> {
                    int changed =
                            jdbc.sql(
                                            """
                                            UPDATE wallet_db.wallet
                                            SET balance = balance - 100
                                            WHERE member_id = ? AND balance >= 100
                                            """)
                                    .param(member)
                                    .update();
                    assertThat(changed).isEqualTo(1);
                });
    }

    @Test
    void Redis_자물쇠() throws Exception {
        Config config = new Config();
        config.useSingleServer().setAddress("redis://" + redisHost + ":" + redisPort);
        RedissonClient redis = Redisson.create(config);
        try {
            measure(
                    "Redis 락",
                    () -> {
                        RLock lock = redis.getLock("lock:wallet:" + member);
                        assertThat(lock.tryLock(10, 5, TimeUnit.SECONDS)).isTrue();
                        try {
                            save(balance("") - 100);
                        } finally {
                            lock.unlock();
                        }
                    });
        } finally {
            redis.shutdown();
        }
    }

    private void measure(String name, Concurrent.ThrowingTask task) throws Exception {
        long start = System.nanoTime();
        assertThat(Concurrent.run(REQUESTS, task)).isEmpty();
        System.out.printf("%s: %d밀리초%n", name, (System.nanoTime() - start) / 1_000_000);
        assertThat(balance("")).isZero();
    }

    private void measure(String name, ThrowingRunnable task) throws Exception {
        measure(name, (int i) -> task.run());
    }

    private long balance(String lock) {
        return jdbc.sql("SELECT balance FROM wallet_db.wallet WHERE member_id = ?" + lock)
                .param(member)
                .query(Long.class)
                .single();
    }

    private void save(long balance) {
        jdbc.sql("UPDATE wallet_db.wallet SET balance = ? WHERE member_id = ?")
                .params(balance, member)
                .update();
    }

    interface ThrowingRunnable {
        void run() throws Exception;
    }
}
