package com.payments.product;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.LoggingCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

@Configuration
@EnableCaching
class ProductCacheConfig implements CachingConfigurer {

    static final String PRODUCT = "product:v1";

    @Bean
    RedisCacheManager cacheManager(RedisConnectionFactory redis) {
        var defaults =
                RedisCacheConfiguration.defaultCacheConfig()
                        // 한꺼번에 사라지지 않게 60초에서 90초 사이로 흩어 놓는다.
                        .entryTtl(
                                (key, value) ->
                                        Duration.ofSeconds(
                                                60 + ThreadLocalRandom.current().nextInt(30)))
                        .serializeValuesWith(
                                SerializationPair.fromSerializer(
                                        new JacksonJsonRedisSerializer<>(ProductView.class)));
        // 지우라고 시켜 놓고 기다리지 않으면, 바로 다음 조회가 옛 메모를 본다. 그래서 끝까지 기다린다.
        var writer = RedisCacheWriter.create(redis, w -> w.enableLocking().immediateWrites());
        return RedisCacheManager.builder(writer)
                .cacheDefaults(defaults)
                .transactionAware() // 커밋한 다음에 지운다.
                .build();
    }

    // Redis가 아프면 로그만 남기고 DB에서 읽는다.
    @Override
    public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler();
    }
}
