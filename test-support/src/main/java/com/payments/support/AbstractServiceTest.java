package com.payments.support;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.mysql.MySQLContainer;

/** 서비스 하나를 진짜 MySQL, Redis, Kafka와 함께 띄운다. 다른 서비스는 가짜다. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractServiceTest {

    static final MySQLContainer MYSQL =
            new MySQLContainer("mysql:8.4").withUsername("root").withPassword("root");
    static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.9.1");

    static {
        Startables.deepStart(MYSQL, REDIS, KAFKA).join();
    }

    @BeforeEach
    void resetOthers() {
        OtherServices.reset();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", REDIS::getFirstMappedPort);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("scheduling.enabled", () -> "false");
        List.of(
                        "services.member",
                        "services.product",
                        "services.order",
                        "services.payment",
                        "services.wallet",
                        "pg.base-url")
                .forEach(name -> registry.add(name, OtherServices.SERVER::baseUrl));
    }
}
