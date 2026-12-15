package com.team.external;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.reset;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

@WireMockTest
class OpenLibraryExternalSourceTest {

    private static final String SEARCH_PATH = "/search.json";
    private static final String JSON_TYPE = "application/json";
    private static final String EMPTY_DOCS_JSON = "{\"docs\":[]}";
    private static final Instant FIXED_NOW = Instant.parse("2026-12-02T00:00:00Z");

    private OpenLibraryExternalSource source;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wmInfo) {
        reset();
        source = new OpenLibraryExternalSource(
                wmInfo.getHttpBaseUrl() + SEARCH_PATH,
                "EscapeHub/1.0 (https://github.com/AfroPistik/EscapeHub_26)",
                Duration.ofMillis(1200),
                new ObjectMapper(),
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void lookupBookReturnsEntityWithAuthorsAndPublishYearAndVerifiesRequest() {
        String json = """
                {
                  "docs": [
                    {
                      "key": "/works/OL450063W",
                      "title": "Frankenstein",
                      "author_name": ["Mary Shelley"],
                      "first_publish_year": 1818
                    }
                  ]
                }
                """;

        WireMockExternalStubs.stubSuccessJson(SEARCH_PATH, JSON_TYPE, json);

        ExternalResult result = source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"));

        assertEquals("openlibrary", source.name());
        assertEquals("openlibrary", result.source());
        assertEquals(FIXED_NOW, result.retrievedAt());
        assertFalse(result.isEmpty());
        assertEquals(1, result.entities().size());

        ExternalEntity entity = result.first().orElseThrow();
        assertEquals("OL450063W", entity.id());
        assertEquals("Frankenstein", entity.label());
        assertEquals(List.of("Mary Shelley"), entity.values(OpenLibraryExternalSource.AUTHOR_PROPERTY));
        assertEquals(List.of("1818"), entity.values(OpenLibraryExternalSource.FIRST_PUBLISH_YEAR_PROPERTY));

        verify(getRequestedFor(urlPathEqualTo(SEARCH_PATH))
                .withHeader("User-Agent", equalTo("EscapeHub/1.0 (https://github.com/AfroPistik/EscapeHub_26)"))
                .withHeader("Accept", equalTo(JSON_TYPE))
                .withQueryParam("title", equalTo("Frankenstein"))
                .withQueryParam("limit", equalTo("10"))
                .withQueryParam("fields", equalTo("key,title,author_name,first_publish_year")));
    }

    @Test
    void lookupEmptyDocsReturnsEmptyResultWithoutException() {
        WireMockExternalStubs.stubEmptyResult(SEARCH_PATH, JSON_TYPE, EMPTY_DOCS_JSON);

        ExternalResult result = source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Unknown Book Title"));

        assertTrue(result.isEmpty());
        assertEquals(FIXED_NOW, result.retrievedAt());
    }

    @Test
    void unsupportedQueryTypeThrowsIllegalArgumentException() {
        assertThrows(
                IllegalArgumentException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley"))
        );
    }

    @Test
    void mapsHttp429ToRateLimited() {
        WireMockExternalStubs.stubRateLimited429(SEARCH_PATH);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"))
        );
        assertEquals(ExternalSourceException.Kind.RATE_LIMITED, ex.kind());
    }

    @Test
    void mapsHttp4xxToUpstreamRejected() {
        WireMockExternalStubs.stubStatus(SEARCH_PATH, 404, "Not Found");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"))
        );
        assertEquals(ExternalSourceException.Kind.UPSTREAM_REJECTED, ex.kind());
    }

    @Test
    void mapsHttp500ToUpstreamError() {
        WireMockExternalStubs.stubInternalServerError500(SEARCH_PATH);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"))
        );
        assertEquals(ExternalSourceException.Kind.UPSTREAM_ERROR, ex.kind());
    }

    @Test
    void mapsConnectionFaultToUpstreamError() {
        WireMockExternalStubs.stubFault(SEARCH_PATH, Fault.CONNECTION_RESET_BY_PEER);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"))
        );
        assertEquals(ExternalSourceException.Kind.UPSTREAM_ERROR, ex.kind());
    }

    @Test
    void mapsInvalidJsonToInvalidResponse() {
        WireMockExternalStubs.stubInvalidJson(SEARCH_PATH, JSON_TYPE);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"))
        );
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void mapsJsonWithoutDocsArrayToInvalidResponse() {
        WireMockExternalStubs.stubSuccessJson(SEARCH_PATH, JSON_TYPE, "{}");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"))
        );
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void mapsBlankBodyToInvalidResponse() {
        WireMockExternalStubs.stubSuccessJson(SEARCH_PATH, JSON_TYPE, "   ");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"))
        );
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void mapsDelayedResponseToTimeout() {
        WireMockExternalStubs.stubTimeoutDelay(SEARCH_PATH, 2200, EMPTY_DOCS_JSON);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"))
        );
        assertEquals(ExternalSourceException.Kind.TIMEOUT, ex.kind());
    }
}