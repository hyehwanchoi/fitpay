package com.payments.order.adapter;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.order.application.DropGatePort;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class RedisDropGate implements DropGatePort {

    private static final Logger log = LoggerFactory.getLogger(RedisDropGate.class);
    private static final Duration TTL = Duration.ofDays(1);

    // Redis 안에서 한 덩어리로 실행된다. 중간에 다른 요청이 끼어들 수 없다.
    private static final RedisScript<Long> ENTER =
            RedisScript.of(
                    """
                    if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then return -1 end
                    if tonumber(redis.call('GET', KEYS[1]) or '0') < 1 then return 0 end
                    redis.call('DECR', KEYS[1])
                    redis.call('SADD', KEYS[2], ARGV[1])
                    redis.call('EXPIRE', KEYS[2], ARGV[2])
                    return 1
                    """,
                    Long.class);

    // 명단에서 지우는 데 성공한 요청만 자리를 하나 늘린다.
    private static final RedisScript<Long> LEAVE =
            RedisScript.of(
                    """
                    if redis.call('SREM', KEYS[2], ARGV[1]) == 1 then return redis.call('INCR', KEYS[1]) end
                    return 0
                    """,
                    Long.class);

    private final StringRedisTemplate redis;

    public RedisDropGate(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void open(long productId, int count) {
        redis.delete(keys(productId));
        redis.opsForValue().set(keys(productId).getFirst(), String.valueOf(count), TTL);
    }

    @Override
    public void enter(long productId, long memberId) {
        long result;
        try {
            result =
                    redis.execute(
                            ENTER,
                            keys(productId),
                            String.valueOf(memberId),
                            String.valueOf(TTL.toSeconds()));
        } catch (DataAccessException e) {
            throw new BusinessException(ErrorCode.DROP_UNAVAILABLE);
        }
        if (result == -1) {
            throw new BusinessException(ErrorCode.ORDER_ALREADY_RENTING);
        }
        if (result == 0) {
            throw new BusinessException(ErrorCode.PRODUCT_OUT_OF_STOCK);
        }
        leaveIfRolledBack(productId, memberId);
    }

    @Override
    public void leave(long productId, long memberId) {
        try {
            redis.execute(LEAVE, keys(productId), String.valueOf(memberId));
        } catch (DataAccessException e) {
            // 자리가 덜 돌아올 뿐, 책이 더 나가지는 않는다.
            log.atWarn()
                    .addKeyValue("event.action", "drop.leave_failed")
                    .addKeyValue("productId", productId)
                    .log("drop.leave_failed");
        }
    }

    // Redis는 DB와 함께 되돌아가지 않는다. DB가 롤백되면 자리를 직접 돌려놓는다.
    private void leaveIfRolledBack(long productId, long memberId) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status != STATUS_COMMITTED) {
                            leave(productId, memberId);
                        }
                    }
                });
    }

    private static List<String> keys(long productId) {
        return List.of("drop:stock:" + productId, "drop:buyers:" + productId);
    }
}
