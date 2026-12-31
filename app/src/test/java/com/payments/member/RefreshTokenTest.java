package com.payments.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
import com.payments.member.auth.AuthService;
import com.payments.member.auth.AuthService.Tokens;
import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import com.payments.support.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

class RefreshTokenTest extends AbstractIntegrationTest {

    @Autowired AuthService auth;
    @Autowired TestData data;
    @Autowired StringRedisTemplate redis;

    @Test
    void 갱신하면_옛_토큰은_못_쓴다() {
        Tokens first = data.login();
        Tokens second = auth.refresh(first.refreshToken());

        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThatThrownBy(() -> auth.refresh(first.refreshToken()))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.AUTH_UNAUTHORIZED);
    }

    @Test
    void 동시에_갱신하면_한_번만_성공한다() throws Exception {
        String token = data.login().refreshToken();

        assertThat(Concurrent.run(5, i -> auth.refresh(token))).hasSize(4);
    }

    @Test
    void Redis에는_토큰_원문이_없고_만료_시간이_있다() {
        String token = data.login().refreshToken();

        assertThat(redis.keys("auth:refresh:*"))
                .isNotEmpty()
                .noneMatch(k -> k.contains(token))
                .allMatch(k -> redis.getExpire(k) > 0);
    }
}
