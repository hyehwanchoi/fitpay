package com.payments.member.auth;

import java.util.Optional;

/** 14일짜리 갱신 토큰을 보관한다. 토큰은 한 번 쓰면 사라진다. */
public interface RefreshTokenStorePort {

    void save(String token, long memberId);

    /** 토큰을 꺼내면서 지운다. 없거나 이미 쓴 토큰이면 비어 있다. */
    Optional<Long> consume(String token);

    void revokeAll(long memberId);
}
