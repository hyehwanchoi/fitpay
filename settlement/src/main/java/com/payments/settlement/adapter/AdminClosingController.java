package com.payments.settlement.adapter;

import com.payments.common.AdminAudit;
import com.payments.common.CurrentMember;
import com.payments.common.MemberPrincipal;
import com.payments.settlement.application.ClosingService;
import com.payments.settlement.domain.DailyRevenue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/revenue-closings/{date}")
class AdminClosingController {

    private final ClosingService service;
    private final AdminAudit audit;
    private final JobOperator jobs;
    private final Job dailyClosingJob;

    AdminClosingController(
            ClosingService service, AdminAudit audit, JobOperator jobs, Job dailyClosingJob) {
        this.service = service;
        this.audit = audit;
        this.jobs = jobs;
        this.dailyClosingJob = dailyClosingJob;
    }

    @GetMapping
    List<DailyRevenue> find(@PathVariable LocalDate date) {
        return service.find(date);
    }

    @PostMapping("/confirm")
    void confirm(@PathVariable LocalDate date) {
        service.confirm(date);
    }

    // 배치는 스스로 트랜잭션을 여러 번 열고 닫는다. 그래서 시켰다는 기록을 먼저 남기고 시작한다.
    @PostMapping("/rerun")
    void rerun(
            @CurrentMember MemberPrincipal admin,
            @PathVariable LocalDate date,
            @Valid @RequestBody RerunRequest r)
            throws Exception {
        audit.run(
                new AdminAudit.Action(
                        admin.memberId(), "CLOSING_RERUN", "closing:" + date, r.reason()),
                Map::of,
                () -> {});
        jobs.start(
                dailyClosingJob,
                new JobParametersBuilder()
                        .addLocalDate("targetDate", date)
                        .addString("runId", UUID.randomUUID().toString())
                        .toJobParameters());
    }

    record RerunRequest(@NotBlank @Size(max = 200) String reason) {}
}
