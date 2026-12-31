package com.payments.support;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;

@Tag("integration")
@SpringBootTest
public abstract class AbstractIntegrationTest {

    // 모든 통합 테스트가 컨테이너 하나를 함께 쓴다. 테스트가 끝나면 자동으로 지워진다.
    static final MySQLContainer MYSQL =
            new MySQLContainer("mysql:8.4").withUsername("root").withPassword("root");

    static {
        MYSQL.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }
}
