package com.payments.support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.mysql.MySQLContainer;

@Tag("integration")
@SpringBootTest
public abstract class AbstractIntegrationTest {

    // 모든 통합 테스트가 컨테이너 하나를 함께 쓴다. 테스트가 끝나면 자동으로 지워진다.
    static final MySQLContainer MYSQL =
            new MySQLContainer("mysql:8.4").withUsername("root").withPassword("root");

    static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    static {
        MYSQL.start();
        REDIS.start();
    }

    @BeforeEach
    void resetPg() {
        FakePg.reset();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("scheduling.enabled", () -> "false");
        registry.add("pg.base-url", FakePg.SERVER::baseUrl);
        registry.add("pg.read-timeout", () -> "1s");
        registry.add("pg.circuit-enabled", () -> "false"); // 차단기는 PgCircuitBreakerTest가 본다
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", REDIS::getFirstMappedPort);
    }
}
