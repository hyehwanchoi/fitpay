package com.payments.order.adapter;

import com.payments.common.Money;
import com.payments.order.application.RentalService;
import com.payments.order.domain.RentalStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/order-lines/{lineId}")
class AdminRentalController {

    private final RentalService service;

    AdminRentalController(RentalService service) {
        this.service = service;
    }

    @PostMapping("/ship")
    void ship(@PathVariable long lineId, @Valid @RequestBody ShipRequest r) {
        service.ship(lineId, r.trackingNo());
    }

    @PostMapping("/deliver")
    void deliver(@PathVariable long lineId) {
        service.deliver(lineId);
    }

    @PostMapping("/receive")
    void receive(@PathVariable long lineId) {
        service.receive(lineId);
    }

    @PostMapping("/inspect")
    void inspect(@PathVariable long lineId, @Valid @RequestBody InspectRequest r) {
        service.inspect(lineId, r.result().status, Money.of(r.forfeitAmount()));
    }

    record ShipRequest(@NotBlank @Size(max = 40) String trackingNo) {}

    record InspectRequest(@NotNull Result result, @PositiveOrZero long forfeitAmount) {}

    enum Result {
        NORMAL(RentalStatus.CLOSED),
        DAMAGED(RentalStatus.DAMAGED),
        LOST(RentalStatus.LOST);

        private final RentalStatus status;

        Result(RentalStatus status) {
            this.status = status;
        }
    }
}
