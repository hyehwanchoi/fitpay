package com.payments.connect;

import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.payment.application.OrderPort;
import org.springframework.stereotype.Component;

@Component
class PaymentOrderModuleAdapter implements OrderPort {

    private final OrderService orders;

    PaymentOrderModuleAdapter(OrderService orders) {
        this.orders = orders;
    }

    @Override
    public Money startPayment(long memberId, String orderNo) {
        return orders.startPayment(memberId, orderNo);
    }

    @Override
    public void markPaid(String orderNo) {
        orders.markPaid(orderNo);
    }

    @Override
    public void markPaymentFailed(String orderNo, String reason) {
        orders.markPaymentFailed(orderNo, reason);
    }

    @Override
    public void cancelPaid(long memberId, String orderNo) {
        orders.cancelPaid(memberId, orderNo);
    }
}
