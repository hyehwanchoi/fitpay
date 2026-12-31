package com.payments.member.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
class RedisRefreshTokenStore implements RefreshTokenStorePort {

    private static final Duration TTL = Duration.ofDays(14);
    // 탭 두 개가 거의 동시에 갱신하는 일은 흔하다. 이 시간 안의 재사용은 도난으로 보지 않는다.
    private static final Duration GRACE = Duration.ofSeconds(10);

    private final StringRedisTemplate redis;
    private final Clock clock;

    RedisRefreshTokenStore(StringRedisTemplate redis, Clock clock) {
        this.redis = redis;
        this.clock = clock;
    }

    @Override
    public void save(String token, long memberId) {
        String hash = sha256(token);
        redis.opsForValue().set("auth:refresh:" + hash, String.valueOf(memberId), TTL);
        redis.opsForSet().add(memberKey(memberId), hash);
        redis.expire(memberKey(memberId), TTL);
    }

    @Override
    public Optional<Long> consume(String token) {
        String hash = sha256(token);
        String memberId = redis.opsForValue().getAndDelete("auth:refresh:" + hash);
        if (memberId == null) {
            revokeIfStolen(hash);
            return Optional.empty();
        }
        redis.opsForValue().set("auth:used:" + hash, memberId + ":" + clock.millis(), TTL);
        redis.opsForSet().remove(memberKey(Long.parseLong(memberId)), hash);
        return Optional.of(Long.parseLong(memberId));
    }

    // 이미 쓴 토큰이 한참 뒤에 다시 왔다면 누군가 훔친 것이다. 그 회원의 토큰을 모두 버린다.
    private void revokeIfStolen(String hash) {
        String used = redis.opsForValue().get("auth:used:" + hash);
        if (used == null) {
            return;
        }
        String[] parts = used.split(":");
        if (clock.millis() - Long.parseLong(parts[1]) > GRACE.toMillis()) {
            revokeAll(Long.parseLong(parts[0]));
        }
    }

    @Override
    public void revokeAll(long memberId) {
        Set<String> hashes = redis.opsForSet().members(memberKey(memberId));
        if (hashes != null) {
            redis.delete(hashes.stream().map(h -> "auth:refresh:" + h).toList());
        }
        redis.delete(memberKey(memberId));
    }

    private static String memberKey(long memberId) {
        return "auth:member:" + memberId + ":refresh";
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
