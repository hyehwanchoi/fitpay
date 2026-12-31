package com.payments.order.application;

/** 선착순 문지기. 자리가 있는 사람만 들여보낸다. */
public interface DropGatePort {

    void open(long productId, int count);

    /** 자리가 없거나 이미 들어온 회원이면 예외. */
    void enter(long productId, long memberId);

    /** 들어왔던 회원이면 자리를 돌려놓는다. 여러 번 불러도 한 번만 늘어난다. */
    void leave(long productId, long memberId);
}
