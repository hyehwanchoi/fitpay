package com.payments.payment.adapter;

import com.payments.common.AdminAudit;
import com.payments.common.CurrentMember;
import com.payments.common.MemberPrincipal;
import com.payments.payment.application.PaymentService;
import com.payments.payment.application.RecoverPaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AdminPaymentController {

    private final PaymentService payments;
    private final RecoverPaymentService recover;
    private final AdminAudit audit;

    AdminPaymentController(
            PaymentService payments, RecoverPaymentService recover, AdminAudit audit) {
        this.payments = payments;
        this.recover = recover;
        this.audit = audit;
    }

    // PG에 묻는 일은 트랜잭션 밖에서 먼저 끝낸다.
    @PostMapping("/api/v1/admin/payments/{paymentKey}/confirm")
    void confirm(
            @CurrentMember MemberPrincipal admin,
            @PathVariable String paymentKey,
            @Valid @RequestBody ConfirmRequest r) {
        var result = recover.ask(paymentKey);
        var action =
                new AdminAudit.Action(
                        admin.memberId(), "PAYMENT_CONFIRM", "payment:" + paymentKey, r.reason());
        audit.run(
                action,
                () -> Map.of("status", payments.status(paymentKey)),
                () -> payments.finishApproval(paymentKey, result));
    }

    record ConfirmRequest(@NotBlank @Size(max = 200) String reason) {}
}
