package com.payments.payment.adapter;

import com.payments.common.CurrentMember;
import com.payments.common.Idempotent;
import com.payments.common.MemberPrincipal;
import com.payments.common.Money;
import com.payments.payment.application.ApprovePaymentService;
import com.payments.payment.application.CancelPaymentService;
import com.payments.payment.application.PaymentService;
import com.payments.payment.domain.Payment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
class PaymentController {

    private final ApprovePaymentService approve;
    private final CancelPaymentService cancel;
    private final PaymentService payments;

    PaymentController(
            ApprovePaymentService approve, CancelPaymentService cancel, PaymentService payments) {
        this.approve = approve;
        this.cancel = cancel;
        this.payments = payments;
    }

    @Idempotent
    @PostMapping("/confirm")
    PaymentResponse confirm(
            @CurrentMember MemberPrincipal me, @Valid @RequestBody ConfirmRequest r) {
        return PaymentResponse.from(
                approve.approve(
                        new ApprovePaymentService.Command(
                                me.memberId(),
                                r.paymentKey(),
                                r.orderNo(),
                                Money.of(r.amount()),
                                Money.of(r.walletAmount() == null ? 0 : r.walletAmount()))));
    }

    @Idempotent
    @PostMapping("/{paymentKey}/cancel")
    PaymentResponse cancel(
            @CurrentMember MemberPrincipal me,
            @PathVariable String paymentKey,
            @Valid @RequestBody CancelRequest r) {
        return PaymentResponse.from(cancel.cancelAll(me.memberId(), paymentKey, r.reason()));
    }

    @GetMapping("/{paymentKey}")
    PaymentResponse get(@CurrentMember MemberPrincipal me, @PathVariable String paymentKey) {
        return PaymentResponse.from(payments.get(me.memberId(), paymentKey));
    }

    record ConfirmRequest(
            @NotBlank @Size(max = 200) String paymentKey,
            @NotBlank String orderNo,
            @PositiveOrZero long amount,
            @PositiveOrZero Long walletAmount) {}

    record CancelRequest(@NotBlank @Size(max = 200) String reason) {}

    record PaymentResponse(
            String paymentKey, String orderNo, String status, long amount, long canceledAmount) {
        static PaymentResponse from(Payment p) {
            return new PaymentResponse(
                    p.paymentKey(),
                    p.orderNo(),
                    p.status().name(),
                    p.amount().amount(),
                    p.canceledAmount().amount());
        }
    }
}
