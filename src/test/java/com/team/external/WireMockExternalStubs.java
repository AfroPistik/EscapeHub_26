package com.team.external;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;

import com.github.tomakehurst.wiremock.http.Fault;

public final class WireMockExternalStubs {

    private WireMockExternalStubs() {
    }

    public static void stubSuccessJson(String path, String contentType, String jsonBody) {
        stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", contentType)
                        .withBody(jsonBody)));
    }

    public static void stubEmptyResult(String path, String contentType, String emptyBody) {
        stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", contentType)
                        .withBody(emptyBody)));
    }

    public static void stubInvalidJson(String path, String contentType) {
        stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", contentType)
                        .withBody("{not valid json")));
    }

    public static void stubStatus(String path, int status, String body) {
        stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse()
                        .withStatus(status)
                        .withBody(body)));
    }

    public static void stubRateLimited429(String path) {
        stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse()
                        .withStatus(429)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"error\":\"Too Many Requests\"}")));
    }

    public static void stubInternalServerError500(String path) {
        stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse()
                        .withStatus(500)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"error\":\"Internal Server Error\"}")));
    }

    public static void stubTimeoutDelay(String path, int delayMillis, String body) {
        stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withFixedDelay(delayMillis)
                        .withBody(body)));
    }

    public static void stubFault(String path, Fault fault) {
        stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse().withFault(fault)));
    }
}