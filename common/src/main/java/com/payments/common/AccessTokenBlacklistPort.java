package com.payments.common;

import java.time.Instant;

/** 로그아웃한 출입증 목록. 출입증이 끝날 때까지만 기억한다. */
public interface AccessTokenBlacklistPort {

    void block(String tokenId, Instant expiresAt);

    boolean isBlocked(String tokenId);
}
