package com.payments.config;

import java.util.List;
import org.flywaydb.core.Flyway;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class FlywayConfig {

    private static final List<String> CONTEXTS =
            List.of("member", "product", "order", "payment", "wallet", "settlement");

    // 컨텍스트마다 자기 데이터베이스와 자기 변경 이력(V1, V2 ...)을 갖는다.
    @Bean
    FlywayMigrationStrategy migratePerContext() {
        return base ->
                CONTEXTS.forEach(
                        context ->
                                Flyway.configure()
                                        .configuration(base.getConfiguration())
                                        .schemas(context + "_db")
                                        .locations("classpath:db/migration/" + context)
                                        .load()
                                        .migrate());
    }
}
