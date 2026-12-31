package com.payments.order.application;

import com.payments.order.domain.Order;
import com.payments.order.domain.ReturnMethod;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface OrderRepository {

    Order insert(Order order);

    /** 바뀐 상태만 저장한다. 그사이 다른 요청이 먼저 바꿨으면 예외. */
    void saveChanges(Order order);

    Optional<Order> find(String orderNo);

    Optional<Order> findByLine(long lineId);

    void saveReturnMethod(long lineId, ReturnMethod method);

    /** 결제 시간이 지난 신청번호들. 결제 중인 신청은 빼고. */
    List<String> findOverdue(Instant now, int limit);

    List<Order> findByMember(long memberId);

    /** 회원이 신청했거나 빌리고 있는 책 번호들. */
    Set<Long> activeProductIds(long memberId);
}
