package com.payments.common;

import java.util.function.Supplier;

/** 관리자가 손으로 하는 일을 기록과 함께 실행한다. */
public interface AdminAudit {

    /** look으로 처리 전과 후의 모습을 찍고, 그 사이에 work를 실행한다. */
    void run(Action action, Supplier<Object> look, Runnable work);

    record Action(long adminId, String name, String target, String reason) {}
}
