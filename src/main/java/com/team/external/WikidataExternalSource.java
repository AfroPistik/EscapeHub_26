package com.team.external;

import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class WikidataExternalSource implements ExternalSource {

    public static final String SOURCE_NAME = "wikidata";
    public static final String DEFAULT_SPARQL_ENDPOINT = "https://query.wikidata.org/sparql";
    public static final String DEFAULT_USER_AGENT =
            "EscapeHub/1.0 (https://github.com/AfroPistik/EscapeHub_26)";
    public static final String SPARQL_RESULTS_JSON = "application/sparql-results+json";
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);
    private static final int ENTITY_LIMIT = 10;

    private final RestClient restClient;
    private final String sparqlEndpoint;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public WikidataExternalSource(ObjectMapper objectMapper) {
        this(
                DEFAULT_SPARQL_ENDPOINT,
                DEFAULT_USER_AGENT,
                DEFAULT_TIMEOUT,
                objectMapper,
                Clock.systemUTC()
        );
    }

    public WikidataExternalSource(String sparqlEndpoint,
                                  String userAgent,
                                  Duration timeout,
                                  ObjectMapper objectMapper,
                                  Clock clock) {
        this.sparqlEndpoint = Objects.requireNonNull(sparqlEndpoint, "sparqlEndpoint");
        Objects.requireNonNull(userAgent, "userAgent");
        Objects.requireNonNull(timeout, "timeout");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
        this.clock = Objects.requireNonNull(clock, "clock");

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        int timeoutMs = (int) Math.min(Integer.MAX_VALUE, Math.max(1, timeout.toMillis()));
        requestFactory.setConnectTimeout(timeoutMs);
        requestFactory.setReadTimeout(timeoutMs);

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.USER_AGENT, userAgent)
                .defaultHeader(HttpHeaders.ACCEPT, SPARQL_RESULTS_JSON)
                .build();
    }

    @Override
    public String name() {
        return SOURCE_NAME;
    }

    @Override
    public ExternalResult lookup(ExternalQuery query) {
        Objects.requireNonNull(query, "query");
        if (query.type() != ExternalQueryType.PERSON) {
            throw new IllegalArgumentException("Unsupported query type for wikidata: " + query.type());
        }

        String sparql = buildPersonSparql(query.term());
        URI targetUri = buildQueryUri(sparqlEndpoint, sparql);

        String responseBody;
        try {
            responseBody = restClient.get()
                    .uri(targetUri)
                    .accept(MediaType.parseMediaType(SPARQL_RESULTS_JSON))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException ex) {
            HttpStatusCode status = ex.getStatusCode();
            if (status.is4xxClientError() && status.value() != 429) {
                throw new ExternalSourceException(
                        ExternalSourceException.Kind.UPSTREAM_REJECTED,
                        "Wikidata rejected the request (HTTP " + status.value() + ")",
                        ex
                );
            }
            if (status.value() == 429) {
                throw new ExternalSourceException(
                        ExternalSourceException.Kind.RATE_LIMITED,
                        "Wikidata rate limit exceeded (HTTP 429)",
                        ex
                );
            }
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.UPSTREAM_ERROR,
                    "Wikidata upstream error (HTTP " + status.value() + ")",
                    ex
            );
        } catch (ResourceAccessException ex) {
            if (isTimeout(ex)) {
                throw new ExternalSourceException(
                        ExternalSourceException.Kind.TIMEOUT,
                        "Wikidata request timed out",
                        ex
                );
            }
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.UPSTREAM_ERROR,
                    "Failed to connect to Wikidata",
                    ex
            );
        } catch (RestClientException ex) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.UPSTREAM_ERROR,
                    "Unexpected error calling Wikidata",
                    ex
            );
        }

        Instant retrievedAt = clock.instant();

        if (responseBody == null || responseBody.isBlank()) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.INVALID_RESPONSE,
                    "Empty response body from Wikidata"
            );
        }

        List<ExternalEntity> entities = parseSparqlBindings(responseBody);
        if (entities.isEmpty()) {
            return ExternalResult.empty(SOURCE_NAME, query, retrievedAt);
        }
        return new ExternalResult(SOURCE_NAME, query, entities, retrievedAt);
    }

    private static String buildPersonSparql(String personName) {
        String escaped = escapeSparqlLiteral(personName);
        return """
                SELECT ?item ?itemLabel ?itemDescription ?parentLabel ?spouseLabel WHERE {
                  {
                    SELECT ?item WHERE {
                      ?item wdt:P31 wd:Q5 ;
                            rdfs:label "@@NAME@@"@en .
                    }
                    LIMIT @@LIMIT@@
                  }
                  OPTIONAL { ?item wdt:P22|wdt:P25 ?parent . }
                  OPTIONAL { ?item wdt:P26 ?spouse . }
                  SERVICE wikibase:label { bd:serviceParam wikibase:language "en,el". }
                }
                """
                .replace("@@NAME@@", escaped)
                .replace("@@LIMIT@@", Integer.toString(ENTITY_LIMIT));
    }

    private static URI buildQueryUri(String endpoint, String sparql) {
        String encodedQuery = URLEncoder.encode(sparql, StandardCharsets.UTF_8);
        String separator = endpoint.contains("?") ? "&" : "?";
        return URI.create(endpoint + separator + "query=" + encodedQuery);
    }

    private List<ExternalEntity> parseSparqlBindings(String body) {
        JsonNode root;
        try {
            root = objectMapper.readTree(body);
        } catch (JacksonException ex) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.INVALID_RESPONSE,
                    "Malformed JSON response from Wikidata",
                    ex
            );
        }

        if (root == null || !root.isObject()) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.INVALID_RESPONSE,
                    "Expected JSON object from Wikidata"
            );
        }

        JsonNode results = root.path("results");
        JsonNode bindings = results.path("bindings");
        if (!results.isObject() || !bindings.isArray()) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.INVALID_RESPONSE,
                    "Missing SPARQL results.bindings array"
            );
        }

        Map<String, EntityBuilder> builders = new LinkedHashMap<>();
        for (JsonNode row : bindings) {
            if (!row.isObject()) {
                throw new ExternalSourceException(
                        ExternalSourceException.Kind.INVALID_RESPONSE,
                        "Invalid binding entry in SPARQL response"
                );
            }
            String itemUri = textValue(row, "item", "value");
            if (itemUri == null || itemUri.isBlank()) {
                continue;
            }
            final String id = extractQid(itemUri);
            final String label = resolveLabel(row, id);
            final String description = resolveDescription(row);

            EntityBuilder builder = builders.computeIfAbsent(
                    id,
                    k -> new EntityBuilder(id, label, description)
            );

            String parentLabel = textValue(row, "parentLabel", "value");
            if (parentLabel != null && !parentLabel.isBlank()) {
                builder.addProperty("parent", parentLabel);
            }

            String spouseLabel = textValue(row, "spouseLabel", "value");
            if (spouseLabel != null && !spouseLabel.isBlank()) {
                builder.addProperty("spouse", spouseLabel);
            }
        }

        List<ExternalEntity> result = new ArrayList<>(builders.size());
        for (EntityBuilder b : builders.values()) {
            result.add(b.build());
        }
        return result;
    }

    private static String resolveLabel(JsonNode row, String fallbackId) {
        String label = textValue(row, "itemLabel", "value");
        return (label == null || label.isBlank()) ? fallbackId : label;
    }

    private static String resolveDescription(JsonNode row) {
        String description = textValue(row, "itemDescription", "value");
        return description == null ? "" : description;
    }

    private static String textValue(JsonNode row, String field, String nestedField) {
        JsonNode node = row.path(field);
        if (node.isMissingNode() || node.isNull()) {
            return null;
        }
        JsonNode val = node.path(nestedField);
        return val.isString() ? val.stringValue() : null;
    }

    private static String extractQid(String uriOrId) {
        int slash = uriOrId.lastIndexOf('/');
        return slash >= 0 ? uriOrId.substring(slash + 1) : uriOrId;
    }

    private static String escapeSparqlLiteral(String input) {
        return input
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private static boolean isTimeout(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof HttpTimeoutException || current instanceof SocketTimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static final class EntityBuilder {
        private final String id;
        private final String label;
        private final String description;
        private final Map<String, Set<String>> props = new LinkedHashMap<>();

        private EntityBuilder(String id, String label, String description) {
            this.id = id;
            this.label = label;
            this.description = description;
        }

        private void addProperty(String key, String value) {
            props.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(value);
        }

        private ExternalEntity build() {
            Map<String, List<String>> converted = new LinkedHashMap<>();
            props.forEach((k, v) -> converted.put(k, List.copyOf(v)));
            return new ExternalEntity(id, label, description, converted);
        }
    }
}