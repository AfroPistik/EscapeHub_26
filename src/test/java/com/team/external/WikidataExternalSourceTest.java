package com.team.external;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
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
class WikidataExternalSourceTest {

    private static final String SPARQL_PATH = "/sparql";
    private static final String SPARQL_JSON_TYPE = "application/sparql-results+json";
    private static final String EMPTY_BINDINGS_JSON = "{\"results\":{\"bindings\":[]}}";
    private static final Instant FIXED_NOW = Instant.parse("2026-12-02T00:00:00Z");

    private WikidataExternalSource source;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wmInfo) {
        reset();
        source = new WikidataExternalSource(
                wmInfo.getHttpBaseUrl() + SPARQL_PATH,
                "EscapeHub/1.0 (https://github.com/AfroPistik/EscapeHub_26)",
                Duration.ofMillis(1200),
                new ObjectMapper(),
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void lookupPersonReturnsEntityWithRelationshipsAndVerifiesRequest() {
        String json = """
                {
                  "results": {
                    "bindings": [
                      {
                        "item": { "value": "http://www.wikidata.org/entity/Q47152" },
                        "itemLabel": { "value": "Mary Shelley" },
                        "itemDescription": { "value": "English novelist" },
                        "parentLabel": { "value": "William Godwin" },
                        "spouseLabel": { "value": "Percy Bysshe Shelley" }
                      },
                      {
                        "item": { "value": "http://www.wikidata.org/entity/Q47152" },
                        "itemLabel": { "value": "Mary Shelley" },
                        "itemDescription": { "value": "English novelist" },
                        "parentLabel": { "value": "Mary Wollstonecraft" }
                      }
                    ]
                  }
                }
                """;

        WireMockExternalStubs.stubSuccessJson(SPARQL_PATH, SPARQL_JSON_TYPE, json);

        ExternalResult result = source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley"));

        assertEquals("wikidata", source.name());
        assertEquals("wikidata", result.source());
        assertEquals(FIXED_NOW, result.retrievedAt());
        assertFalse(result.isEmpty());
        assertEquals(1, result.entities().size());

        ExternalEntity entity = result.first().orElseThrow();
        assertEquals("Q47152", entity.id());
        assertEquals("Mary Shelley", entity.label());
        assertEquals(List.of("William Godwin", "Mary Wollstonecraft"), entity.values("parent"));
        assertEquals(List.of("Percy Bysshe Shelley"), entity.values("spouse"));

        verify(getRequestedFor(urlPathEqualTo(SPARQL_PATH))
                .withHeader("User-Agent", equalTo("EscapeHub/1.0 (https://github.com/AfroPistik/EscapeHub_26)"))
                .withHeader("Accept", equalTo(SPARQL_JSON_TYPE))
                .withQueryParam("query", containing("Mary Shelley"))
                .withQueryParam("query", containing("LIMIT 10")));
    }

    @Test
    void escapesSpecialCharactersInPersonName() {
        WireMockExternalStubs.stubEmptyResult(SPARQL_PATH, SPARQL_JSON_TYPE, EMPTY_BINDINGS_JSON);

        ExternalResult result = source.lookup(
                new ExternalQuery(ExternalQueryType.PERSON, "Test \"Quote\" \\ Slash")
        );

        assertTrue(result.isEmpty());
        verify(getRequestedFor(urlPathEqualTo(SPARQL_PATH))
                .withQueryParam("query", containing("Test \\\"Quote\\\" \\\\ Slash")));
    }

    @Test
    void lookupEmptyBindingsReturnsEmptyResultWithoutException() {
        WireMockExternalStubs.stubEmptyResult(SPARQL_PATH, SPARQL_JSON_TYPE, EMPTY_BINDINGS_JSON);

        ExternalResult result = source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Unknown Person"));

        assertTrue(result.isEmpty());
        assertEquals(FIXED_NOW, result.retrievedAt());
    }

    @Test
    void unsupportedQueryTypeThrowsIllegalArgumentException() {
        assertThrows(
                IllegalArgumentException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"))
        );
    }

    @Test
    void mapsHttp429ToRateLimited() {
        WireMockExternalStubs.stubRateLimited429(SPARQL_PATH);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace"))
        );
        assertEquals(ExternalSourceException.Kind.RATE_LIMITED, ex.kind());
    }

    @Test
    void mapsHttp4xxToUpstreamRejected() {
        WireMockExternalStubs.stubStatus(SPARQL_PATH, 400, "Bad Request");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace"))
        );
        assertEquals(ExternalSourceException.Kind.UPSTREAM_REJECTED, ex.kind());
    }

    @Test
    void mapsHttp500ToUpstreamError() {
        WireMockExternalStubs.stubInternalServerError500(SPARQL_PATH);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace"))
        );
        assertEquals(ExternalSourceException.Kind.UPSTREAM_ERROR, ex.kind());
    }

    @Test
    void mapsConnectionFaultToUpstreamError() {
        WireMockExternalStubs.stubFault(SPARQL_PATH, Fault.CONNECTION_RESET_BY_PEER);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace"))
        );
        assertEquals(ExternalSourceException.Kind.UPSTREAM_ERROR, ex.kind());
    }

    @Test
    void mapsInvalidJsonToInvalidResponse() {
        WireMockExternalStubs.stubInvalidJson(SPARQL_PATH, SPARQL_JSON_TYPE);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace"))
        );
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void mapsJsonWithoutBindingsToInvalidResponse() {
        WireMockExternalStubs.stubSuccessJson(SPARQL_PATH, SPARQL_JSON_TYPE, "{}");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace"))
        );
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void mapsBlankBodyToInvalidResponse() {
        WireMockExternalStubs.stubSuccessJson(SPARQL_PATH, SPARQL_JSON_TYPE, "   ");

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace"))
        );
        assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
    }

    @Test
    void mapsDelayedResponseToTimeout() {
        WireMockExternalStubs.stubTimeoutDelay(SPARQL_PATH, 2200, EMPTY_BINDINGS_JSON);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace"))
        );
        assertEquals(ExternalSourceException.Kind.TIMEOUT, ex.kind());
    }
}