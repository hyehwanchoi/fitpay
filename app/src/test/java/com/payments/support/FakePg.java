package com.payments.support;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.github.tomakehurst.wiremock.WireMockServer;

/** 통합 테스트용 가짜 PG. 원하는 답을 정하고, 몇 번 불렸는지 센다. */
public final class FakePg {

    static final WireMockServer SERVER = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        SERVER.start();
    }

    public static void reset() {
        SERVER.resetAll();
        reply("confirm", 200, "{\"status\": \"DONE\"}");
        reply("cancel", 200, "{\"status\": \"CANCELED\"}");
    }

    /** path는 confirm, cancel 또는 결제 키. */
    public static void reply(String path, int status, String body) {
        SERVER.stubFor(any(urlPathMatching(".*/" + path)).willReturn(jsonResponse(body, status)));
    }

    /** 처리는 했지만 답을 늦게 준다. */
    public static void slow(String path) {
        SERVER.stubFor(
                any(urlPathMatching(".*/" + path))
                        .willReturn(okJson("{\"status\": \"DONE\"}").withFixedDelay(2500)));
    }

    public static int count(String path, String paymentKey) {
        return (int)
                SERVER.getAllServeEvents().stream()
                        .map(e -> e.getRequest())
                        .filter(
                                r ->
                                        r.getUrl().endsWith("/" + path)
                                                && (r.getUrl() + r.getBodyAsString())
                                                        .contains(paymentKey))
                        .count();
    }

    private FakePg() {}
}
