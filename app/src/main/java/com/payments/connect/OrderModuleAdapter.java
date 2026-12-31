package com.payments.connect;

import com.payments.member.ActiveOrderPort;
import com.payments.order.application.OrderService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
class OrderModuleAdapter implements ActiveOrderPort {

    private final ObjectProvider<OrderService> orders;

    // 신청도 회원을 쓰고 회원도 신청을 쓴다. 필요할 때 꺼내서 서로 기다리는 일을 피한다.
    OrderModuleAdapter(ObjectProvider<OrderService> orders) {
        this.orders = orders;
    }

    @Override
    public boolean hasActiveOrder(long memberId) {
        return orders.getObject().hasActiveOrder(memberId);
    }
}
