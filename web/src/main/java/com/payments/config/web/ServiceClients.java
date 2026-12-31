package com.payments.config.web;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** 다른 서비스를 부르는 도구. 시간 제한, traceId 전달, 오류 변환을 한곳에서 한다. */
@Component
public class ServiceClients {

    private static final Logger log = LoggerFactory.getLogger(ServiceClients.class);

    private final ObjectMapper json;
    private final RestClient.Builder builder;

    ServiceClients(ObjectMapper json, RestClient.Builder builder) {
        this.json = json;
        this.builder = builder;
    }

    public RestClient to(String baseUrl) {
        var http =
                HttpClient.newBuilder()
                        .version(HttpClient.Version.HTTP_1_1)
                        .connectTimeout(Duration.ofSeconds(1))
                        .build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(3));
        return builder.clone()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .requestInterceptor(
                        (request, body, next) -> {
                            if (MDC.get(TraceIdFilter.KEY) != null) {
                                request.getHeaders()
                                        .set(TraceIdFilter.HEADER, MDC.get(TraceIdFilter.KEY));
                            }
                            try {
                                return next.execute(request, body);
                            } catch (IOException e) {
                                log.atWarn()
                                        .addKeyValue("event.action", "service.unavailable")
                                        .addKeyValue("url", request.getURI())
                                        .setCause(e)
                                        .log("service.unavailable");
                                throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
                            }
                        })
                .defaultStatusHandler(
                        HttpStatusCode::isError,
                        (request, response) -> {
                            throw toException(response.getBody().readAllBytes());
                        })
                .build();
    }

    // 상대가 알려 준 code를 그대로 살린다. 모르는 응답이면 상대가 아픈 것으로 본다.
    private BusinessException toException(byte[] body) {
        try {
            JsonNode problem = json.readTree(body);
            return new BusinessException(
                    ErrorCode.valueOf(problem.get("code").asString()),
                    problem.path("detail").asString());
        } catch (RuntimeException e) {
            return new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
    }
}
