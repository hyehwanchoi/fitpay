package com.payments.config.security;

import com.payments.common.AccessTokenBlacklistPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
class RedisAccessTokenBlacklist implements AccessTokenBlacklistPort {

    private final StringRedisTemplate redis;
    private final Clock clock;

    RedisAccessTokenBlacklist(StringRedisTemplate redis, Clock clock) {
        this.redis = redis;
        this.clock = clock;
    }

    @Override
    public void block(String tokenId, Instant expiresAt) {
        Duration left = Duration.between(clock.instant(), expiresAt);
        if (left.isPositive()) {
            redis.opsForValue().set("auth:blacklist:" + tokenId, "1", left);
        }
    }

    @Override
    public boolean isBlocked(String tokenId) {
        return Boolean.TRUE.equals(redis.hasKey("auth:blacklist:" + tokenId));
    }
}
