package com.payments.payment.adapter;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml의 pg 아래 값들. */
@ConfigurationProperties("pg")
public record PgProperties(
        String baseUrl, String secretKey, Duration connectTimeout, Duration readTimeout) {

    @Override
    public String toString() {
        return "PgProperties[" + baseUrl + "]";
    }
}
