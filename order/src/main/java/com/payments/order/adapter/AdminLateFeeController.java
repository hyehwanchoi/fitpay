package com.payments.order.adapter;

import com.payments.common.AdminAudit;
import com.payments.common.CurrentMember;
import com.payments.common.MemberPrincipal;
import com.payments.common.Money;
import com.payments.order.application.OverdueService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AdminLateFeeController {

    private final OverdueService overdue;
    private final AdminAudit audit;

    AdminLateFeeController(OverdueService overdue, AdminAudit audit) {
        this.overdue = overdue;
        this.audit = audit;
    }

    @PostMapping("/api/v1/admin/order-lines/{lineId}/late-fee-waivers")
    void waive(
            @CurrentMember MemberPrincipal admin,
            @PathVariable long lineId,
            @Valid @RequestBody WaiveRequest r) {
        var action =
                new AdminAudit.Action(
                        admin.memberId(), "LATE_FEE_WAIVE", "order-line:" + lineId, r.reason());
        audit.run(
                action,
                () -> Map.of("lateFee", overdue.lateFee(lineId).amount()),
                () -> overdue.waive(lineId, Money.of(r.amount()), r.reason()));
    }

    record WaiveRequest(@Positive long amount, @NotBlank @Size(max = 200) String reason) {}
}
