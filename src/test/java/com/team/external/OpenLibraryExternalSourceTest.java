package com.team.external;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.reset;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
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

    private static final Instant FIXED_NOW = Instant.parse("2026-12-08T00:00:00Z");
    private static final String USER_AGENT = "EscapeHub/1.0 (https://github.com/AfroPistik/EscapeHub_26)";
    private static final String EMPTY_DOCS = "{\"numFound\":0,\"docs\":[]}";

    private OpenLibraryExternalSource source;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wmInfo) {
        reset();
        source = new OpenLibraryExternalSource(
                wmInfo.getHttpBaseUrl() + "/search.json",
                USER_AGENT,
                Duration.ofMillis(1200),
                new ObjectMapper(),
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    private static ExternalQuery frankenstein() {
        return new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein");
    }

    private static void stubJson(int status, String body) {
        stubFor(get(urlPathEqualTo("/search.json"))
                .willReturn(aResponse()
                        .withStatus(status)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    @Test
    void lookupBookMapsAuthorAndFirstPublishYearAndVerifiesRequest() {
        stubJson(200, """
                {
                  "numFound": 1,
                  "docs": [
                    {
                      "key": "/works/OL450063W",
                      "title": "Frankenstein",
                      "author_name": ["Mary Shelley"],
                      "first_publish_year": 1818
                    }
                  ]
                }
                """);

        ExternalResult result = source.lookup(frankenstein());

        assertEquals("openlibrary", source.name());
        assertEquals("openlibrary", result.source());
        assertEquals(FIXED_NOW, result.retrievedAt());
        assertFalse(result.isEmpty());

        ExternalEntity entity = result.first().orElseThrow();
        assertEquals("OL450063W", entity.id());
        assertEquals("Frankenstein", entity.label());
        assertEquals(List.of("Mary Shelley"), entity.values("author"));
        assertEquals(List.of("1818"), entity.values("firstPublishYear"));

        verify(getRequestedFor(urlPathEqualTo("/search.json"))
                .withHeader("User-Agent", equalTo(USER_AGENT))
                .withHeader("Accept", equalTo("application/json"))
                .withQueryParam("title", equalTo("Frankenstein"))
                .withQueryParam("limit", equalTo("10")));
    }

    @Test
    void lookupBookWithSeveralAuthorsKeepsAllOfThem() {
        stubJson(200, """
                {"docs":[{"key":"/works/OL1W","title":"Good Omens",
                  "author_name":["Terry Pratchett","Neil Gaiman"],"first_publish_year":1990}]}
                """);

        ExternalEntity entity = source.lookup(frankenstein()).first().orElseThrow();

        assertEquals(List.of("Terry Pratchett", "Neil Gaiman"), entity.values("author"));
    }

    @Test
    void lookupBookWithoutAuthorOrYearHasNoSuchProperties() {
        stubJson(200, "{\"docs\":[{\"key\":\"/works/OL2W\",\"title\":\"Anonymous\"}]}");

        ExternalEntity entity = source.lookup(frankenstein()).first().orElseThrow();

        assertTrue(entity.values("author").isEmpty());
        assertTrue(entity.values("firstPublishYear").isEmpty());
    }

    @Test
    void skipsDocsWithoutKey() {
        stubJson(200, "{\"docs\":[{\"title\":\"No key\"},{\"key\":\"/works/OL3W\",\"title\":\"With key\"}]}");

        ExternalResult result = source.lookup(frankenstein());

        assertEquals(1, result.entities().size());
        assertEquals("OL3W", result.first().orElseThrow().id());
    }

    @Test
    void lookupEmptyDocsReturnsEmptyResultWithoutException() {
        stubJson(200, EMPTY_DOCS);

        ExternalResult result = source.lookup(frankenstein());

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
        stubJson(429, "Too Many Requests");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));
        assertEquals(ExternalSourceException.Kind.RATE_LIMITED, ex.kind());
    }

    @Test
    void mapsHttp4xxToUpstreamRejected() {
        stubJson(404, "Not Found");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));
        assertEquals(ExternalSourceException.Kind.UPSTREAM_REJECTED, ex.kind());
    }

    @Test
    void mapsHttp5xxToUpstreamError() {
        stubJson(503, "Service Unavailable");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));
        assertEquals(ExternalSourceException.Kind.UPSTREAM_ERROR, ex.kind());
    }

    @Test
    void mapsConnectionFaultToUpstreamError() {
        stubFor(get(urlPathEqualTo("/search.json"))
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));
        assertEquals(ExternalSourceException.Kind.UPSTREAM_ERROR, ex.kind());
    }

    @Test
    void mapsInvalidJsonToInvalidResponse() {
        stubJson(200, "{not valid json");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void mapsJsonWithoutDocsToInvalidResponse() {
        stubJson(200, "{}");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void mapsWrongShapeOfDocsToInvalidResponse() {
        stubJson(200, "{\"docs\":\"not an array\"}");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void mapsBlankBodyToInvalidResponse() {
        stubJson(200, "   ");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void mapsDelayedResponseToTimeout() {
        stubFor(get(urlPathEqualTo("/search.json"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withFixedDelay(2200)
                        .withBody(EMPTY_DOCS)));

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));
        assertEquals(ExternalSourceException.Kind.TIMEOUT, ex.kind());
    }

    @Test
    void mapsNonObjectDocsEntryToInvalidResponse() {
        stubJson(200, "{\"docs\":[\"not an object\"]}");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void usesWorkIdAsLabelWhenTitleIsMissing() {
        stubJson(200, "{\"docs\":[{\"key\":\"/works/OL4W\"}]}");

        ExternalEntity entity = source.lookup(frankenstein()).first().orElseThrow();

        assertEquals("OL4W", entity.id());
        assertEquals("OL4W", entity.label());
    }

    @Test
    void encodesGreekAndAmpersandInTitle() {
        stubJson(200, EMPTY_DOCS);

        source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Φάουστ&Γκαίτε"));

        verify(getRequestedFor(urlPathEqualTo("/search.json"))
                .withQueryParam("title", equalTo("Φάουστ&Γκαίτε")));
    }

    @Test
    void mapsNonObjectRootToInvalidResponse() {
        stubJson(200, "[1,2,3]");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class, () -> source.lookup(frankenstein()));

        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void ignoresFirstPublishYearThatIsNotANumber() {
        stubJson(200, """
                {"docs":[{"key":"/works/OL5W","title":"Frankenstein",
                  "author_name":["Mary Shelley"],"first_publish_year":"1818"}]}
                """);

        ExternalEntity entity = source.lookup(frankenstein()).first().orElseThrow();

        assertEquals(List.of("Mary Shelley"), entity.values("author"));
        assertTrue(entity.values("firstPublishYear").isEmpty());
    }


}