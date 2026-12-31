package com.payments.payment.adapter;

import com.payments.common.Money;
import com.payments.payment.application.PgPort;
import com.payments.payment.application.PgResult;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@EnableConfigurationProperties(PgProperties.class)
public class TossPgAdapter implements PgPort {

    private static final Logger log = LoggerFactory.getLogger(TossPgAdapter.class);

    private final RestClient http;
    private final PgApiLogWriter apiLog;

    public TossPgAdapter(PgProperties pg, PgApiLogWriter apiLog) {
        this.apiLog = apiLog;
        var factory =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder()
                                .version(HttpClient.Version.HTTP_1_1)
                                .connectTimeout(pg.connectTimeout())
                                .build());
        factory.setReadTimeout(pg.readTimeout());
        this.http =
                RestClient.builder()
                        .requestFactory(factory)
                        .baseUrl(pg.baseUrl())
                        .defaultHeaders(h -> h.setBasicAuth(pg.secretKey(), ""))
                        .build();
    }

    @Override
    public PgResult approve(String paymentKey, String orderNo, Money amount) {
        return send(
                "APPROVE",
                paymentKey,
                http.post()
                        .uri("/v1/payments/confirm")
                        .body(
                                Map.of(
                                        "paymentKey",
                                        paymentKey,
                                        "orderId",
                                        orderNo,
                                        "amount",
                                        amount.amount())));
    }

    @Override
    public PgResult cancel(String paymentKey, String cancelKey, Money amount, String reason) {
        return retry(
                () ->
                        send(
                                "CANCEL",
                                paymentKey,
                                http.post()
                                        .uri("/v1/payments/{key}/cancel", paymentKey)
                                        .header("Idempotency-Key", cancelKey)
                                        .body(
                                                Map.of(
                                                        "cancelReason",
                                                        reason,
                                                        "cancelAmount",
                                                        amount.amount()))));
    }

    @Override
    public PgResult find(String paymentKey) {
        return retry(
                () -> send("GET", paymentKey, http.get().uri("/v1/payments/{key}", paymentKey)));
    }

    // 여러 번 해도 괜찮은 조회와 취소에만 쓴다. 승인에는 쓰지 않는다.
    private static PgResult retry(Supplier<PgResult> call) {
        PgResult result = call.get();
        for (int attempt = 1;
                attempt < 3 && result.outcome() == PgResult.Outcome.UNKNOWN;
                attempt++) {
            Duration wait = Duration.ofMillis(100L << attempt);
            log.atWarn()
                    .addKeyValue("event.action", "pg.retry")
                    .addKeyValue("attempt", attempt)
                    .addKeyValue("error.code", result.code())
                    .log("pg.retry");
            LockSupport.parkNanos(wait.toNanos());
            result = call.get();
        }
        return result;
    }

    private PgResult send(String api, String paymentKey, RestClient.RequestHeadersSpec<?> request) {
        long start = System.nanoTime();
        var status = new AtomicReference<Integer>();
        PgResult result;
        try {
            result =
                    request.exchange(
                            (req, res) -> {
                                status.set(res.getStatusCode().value());
                                return toResult(
                                        res.getStatusCode(), res.bodyTo(TossResponse.class));
                            });
        } catch (ResourceAccessException e) {
            result = PgResult.unknown("PG_TIMEOUT");
        } catch (RestClientException e) {
            result = PgResult.unknown("PG_BAD_RESPONSE");
        }
        apiLog.write(
                paymentKey, api, status.get(), result, (System.nanoTime() - start) / 1_000_000);
        return result;
    }

    private static PgResult toResult(HttpStatusCode http, TossResponse body) {
        if (http.is2xxSuccessful()) {
            return PgResult.success(body.status());
        }
        if (http.is5xxServerError() || "ALREADY_PROCESSED_PAYMENT".equals(body.code())) {
            return PgResult.unknown(http.is5xxServerError() ? "PG_SERVER_ERROR" : body.code());
        }
        return PgResult.rejected(body.code());
    }

    record TossResponse(String status, String code) {}
}
