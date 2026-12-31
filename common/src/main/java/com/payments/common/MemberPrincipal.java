package com.payments.common;

import java.time.Instant;

/** 로그인한 회원. 본인 것인지 확인할 때 쓴다. */
public record MemberPrincipal(long memberId, String role, String tokenId, Instant expiresAt) {

    public void requireSelf(long targetId) {
        if (memberId != targetId) {
            // 남의 것이면 있다는 사실도 숨긴다.
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
    }
}
