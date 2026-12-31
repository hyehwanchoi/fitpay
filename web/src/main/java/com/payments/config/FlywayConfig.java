package com.payments.config;

import java.util.List;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 서비스가 맡은 데이터베이스만 변경 이력을 적용한다. */
@Configuration
class FlywayConfig {

    @Bean
    FlywayMigrationStrategy migratePerContext(
            @Value("${service.schemas}") List<String> contexts,
            @Value("${service.common-tables:false}") boolean commonTables) {
        return base ->
                contexts.forEach(
                        context -> {
                            configure(base, context, context).load().migrate();
                            if (commonTables) {
                                // 모든 서비스에 똑같이 필요한 테이블은 이력을 따로 관리한다.
                                configure(base, context, "common")
                                        .table("flyway_common_history")
                                        .baselineOnMigrate(true)
                                        .baselineVersion("0")
                                        .load()
                                        .migrate();
                            }
                        });
    }

    private static FluentConfiguration configure(Flyway base, String context, String folder) {
        return Flyway.configure()
                .configuration(base.getConfiguration())
                .schemas(context + "_db")
                .locations("classpath:db/migration/" + folder);
    }
}
