package com.payments.support;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.payments.common.ErrorCode;

/** 다른 서비스와 PG를 흉내 낸다. 원하는 답을 정하고, 몇 번 불렸는지 센다. */
public final class OtherServices {

    static final WireMockServer SERVER = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        SERVER.start();
    }

    public static String baseUrl() {
        return SERVER.baseUrl();
    }

    public static void reset() {
        SERVER.resetAll();
    }

    public static void reply(String path, int status, String body) {
        SERVER.stubFor(any(urlPathEqualTo(path)).willReturn(jsonResponse(body, status)));
    }

    /** 우리 서비스의 오류 응답. 예: refuse("/internal/products/1/reserve", ErrorCode.PRODUCT_OUT_OF_STOCK) */
    public static void refuse(String path, ErrorCode code) {
        reply(
                path,
                code.status(),
                "{\"code\": \"" + code + "\", \"detail\": \"" + code.message() + "\"}");
    }

    public static void slow(String path, int millis) {
        SERVER.stubFor(any(urlPathEqualTo(path)).willReturn(okJson("{}").withFixedDelay(millis)));
    }

    public static int count(String path) {
        return SERVER.findAll(anyRequestedFor(urlPathEqualTo(path))).size();
    }

    public static String lastHeader(String path, String name) {
        return SERVER.findAll(anyRequestedFor(urlPathEqualTo(path))).getLast().getHeader(name);
    }

    private OtherServices() {}
}
