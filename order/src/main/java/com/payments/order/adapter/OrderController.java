package com.payments.order.adapter;

import com.payments.common.CurrentMember;
import com.payments.common.Idempotent;
import com.payments.common.MemberPrincipal;
import com.payments.order.application.OrderService;
import com.payments.order.application.RentalService;
import com.payments.order.domain.Order;
import com.payments.order.domain.OrderLine;
import com.payments.order.domain.ReturnMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders")
class OrderController {

    private final OrderService service;
    private final RentalService rentals;

    OrderController(OrderService service, RentalService rentals) {
        this.rentals = rentals;
        this.service = service;
    }

    @Idempotent
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OrderResponse create(
            @CurrentMember MemberPrincipal me, @Valid @RequestBody CreateRequest request) {
        return OrderResponse.from(service.create(me.memberId(), request.productIds()));
    }

    @GetMapping
    List<OrderResponse> list(@CurrentMember MemberPrincipal me) {
        return service.list(me.memberId()).stream().map(OrderResponse::from).toList();
    }

    @GetMapping("/{orderNo}")
    OrderResponse get(@CurrentMember MemberPrincipal me, @PathVariable String orderNo) {
        return OrderResponse.from(service.get(me.memberId(), orderNo));
    }

    @PostMapping("/{orderNo}/cancel")
    OrderResponse cancel(@CurrentMember MemberPrincipal me, @PathVariable String orderNo) {
        return OrderResponse.from(service.cancel(me.memberId(), orderNo));
    }

    @PostMapping("/{orderNo}/lines/{lineId}/return-request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void requestReturn(
            @CurrentMember MemberPrincipal me,
            @PathVariable String orderNo,
            @PathVariable long lineId,
            @Valid @RequestBody ReturnRequest r) {
        rentals.requestReturn(me.memberId(), orderNo, lineId, r.method());
    }

    record ReturnRequest(@NotNull ReturnMethod method) {}

    record CreateRequest(@NotEmpty @Size(max = 5) List<@NotNull Long> productIds) {}

    record OrderResponse(
            String orderNo, String status, long rentalFee, long deposit, List<LineResponse> lines) {
        static OrderResponse from(Order o) {
            return new OrderResponse(
                    o.orderNo(),
                    o.status().name(),
                    o.totalRentalFee().amount(),
                    o.totalDeposit().amount(),
                    o.lines().stream().map(LineResponse::from).toList());
        }
    }

    record LineResponse(
            Long lineId, long productId, String title, String status, LocalDate dueDate) {
        static LineResponse from(OrderLine l) {
            return new LineResponse(
                    l.id(), l.productId(), l.title(), l.status().name(), l.dueDate());
        }
    }
}
