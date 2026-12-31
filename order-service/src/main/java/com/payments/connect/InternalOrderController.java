package com.payments.connect;

import com.payments.common.Money;
import com.payments.order.application.OrderService;
import com.payments.order.domain.OrderStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 결제와 회원 서비스가 부른다. */
@RestController
@RequestMapping("/internal")
class InternalOrderController {

    private final OrderService orders;

    InternalOrderController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/members/{memberId}/has-active-order")
    boolean hasActiveOrder(@PathVariable long memberId) {
        return orders.hasActiveOrder(memberId);
    }

    @PostMapping("/orders/{orderNo}/start-payment")
    Money startPayment(@PathVariable String orderNo, @RequestParam long memberId) {
        return orders.startPayment(memberId, orderNo);
    }

    // 결제 서비스가 답을 못 받고 다시 부를 수 있다. 이미 취소됐으면 성공으로 답한다.
    @PostMapping("/orders/{orderNo}/cancel-paid")
    void cancelPaid(@PathVariable String orderNo, @RequestParam long memberId) {
        if (orders.get(memberId, orderNo).status() != OrderStatus.CANCELED) {
            orders.cancelPaid(memberId, orderNo);
        }
    }
}
