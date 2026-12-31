package com.payments.order.application;

import com.payments.common.Money;

/** 신청이 책에게 부탁하는 일. 신청 쪽 말로 적고, 구현은 바깥에 둔다. */
public interface ProductPort {

    /** 빌릴 수 있는 책인지 확인하고 지금 값을 가져온다. */
    BookSnapshot load(long productId);

    /** 한 권을 잡아 둔다. 남은 책이 없으면 예외. */
    void reserve(long productId);

    /** 잡아 둔 한 권을 돌려놓는다. */
    void release(long productId);

    /** 선착순을 열고 빌릴 수 있는 권수를 돌려받는다. */
    int openDrop(long productId);

    record BookSnapshot(
            long productId, String title, Money rentalFee, Money deposit, boolean dropOpen) {}
}
