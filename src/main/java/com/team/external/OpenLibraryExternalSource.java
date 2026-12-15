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
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

/**
 * Client του Open Library (E5-S3). Αναζητά βιβλία ανά τίτλο μέσω του search.json.
 *
 * <p>Κάθε εύρημα γίνεται {@link ExternalEntity} με id το work id (π.χ. OL450063W), label τον τίτλο
 * και ιδιότητες {@code author} (όλοι οι συγγραφείς) και {@code firstPublishYear}.
 */
public final class OpenLibraryExternalSource implements ExternalSource {

    public static final String SOURCE_NAME = "openlibrary";
    public static final String DEFAULT_SEARCH_ENDPOINT = "https://openlibrary.org/search.json";
    public static final String DEFAULT_USER_AGENT = WikidataExternalSource.DEFAULT_USER_AGENT;
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);

    /** Τα κλειδιά των ιδιοτήτων του ExternalEntity (τα διαβάζει το E5-S7). */
    public static final String AUTHOR_PROPERTY = "author";
    public static final String FIRST_PUBLISH_YEAR_PROPERTY = "firstPublishYear";

    private static final int BOOK_LIMIT = 10;
    private static final String FIELDS = "key,title,author_name,first_publish_year";

    private final RestClient restClient;
    private final String searchEndpoint;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OpenLibraryExternalSource(ObjectMapper objectMapper) {
        this(
                DEFAULT_SEARCH_ENDPOINT,
                DEFAULT_USER_AGENT,
                DEFAULT_TIMEOUT,
                objectMapper,
                Clock.systemUTC()
        );
    }

    public OpenLibraryExternalSource(String searchEndpoint,
                                     String userAgent,
                                     Duration timeout,
                                     ObjectMapper objectMapper,
                                     Clock clock) {
        this.searchEndpoint = Objects.requireNonNull(searchEndpoint, "searchEndpoint");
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
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public String name() {
        return SOURCE_NAME;
    }

    @Override
    public ExternalResult lookup(ExternalQuery query) {
        Objects.requireNonNull(query, "query");
        if (query.type() != ExternalQueryType.BOOK) {
            throw new IllegalArgumentException("Unsupported query type for openlibrary: " + query.type());
        }

        URI targetUri = buildSearchUri(searchEndpoint, query.term());

        String responseBody;
        try {
            responseBody = restClient.get()
                    .uri(targetUri)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException ex) {
            HttpStatusCode status = ex.getStatusCode();
            if (status.is4xxClientError() && status.value() != 429) {
                throw new ExternalSourceException(
                        ExternalSourceException.Kind.UPSTREAM_REJECTED,
                        "Open Library rejected the request (HTTP " + status.value() + ")",
                        ex
                );
            }
            if (status.value() == 429) {
                throw new ExternalSourceException(
                        ExternalSourceException.Kind.RATE_LIMITED,
                        "Open Library rate limit exceeded (HTTP 429)",
                        ex
                );
            }
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.UPSTREAM_ERROR,
                    "Open Library upstream error (HTTP " + status.value() + ")",
                    ex
            );
        } catch (ResourceAccessException ex) {
            if (isTimeout(ex)) {
                throw new ExternalSourceException(
                        ExternalSourceException.Kind.TIMEOUT,
                        "Open Library request timed out",
                        ex
                );
            }
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.UPSTREAM_ERROR,
                    "Failed to connect to Open Library",
                    ex
            );
        } catch (RestClientException ex) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.UPSTREAM_ERROR,
                    "Unexpected error calling Open Library",
                    ex
            );
        }

        Instant retrievedAt = clock.instant();

        if (responseBody == null || responseBody.isBlank()) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.INVALID_RESPONSE,
                    "Empty response body from Open Library"
            );
        }

        List<ExternalEntity> entities = parseDocs(responseBody);
        if (entities.isEmpty()) {
            return ExternalResult.empty(SOURCE_NAME, query, retrievedAt);
        }
        return new ExternalResult(SOURCE_NAME, query, entities, retrievedAt);
    }

    private static URI buildSearchUri(String endpoint, String title) {
        String separator = endpoint.contains("?") ? "&" : "?";
        return URI.create(endpoint + separator
                + "title=" + URLEncoder.encode(title, StandardCharsets.UTF_8)
                + "&limit=" + BOOK_LIMIT
                + "&fields=" + URLEncoder.encode(FIELDS, StandardCharsets.UTF_8));
    }

    private List<ExternalEntity> parseDocs(String body) {
        JsonNode root;
        try {
            root = objectMapper.readTree(body);
        } catch (JacksonException ex) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.INVALID_RESPONSE,
                    "Malformed JSON response from Open Library",
                    ex
            );
        }

        if (root == null || !root.isObject()) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.INVALID_RESPONSE,
                    "Expected JSON object from Open Library"
            );
        }

        JsonNode docs = root.path("docs");
        if (!docs.isArray()) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.INVALID_RESPONSE,
                    "Missing docs array in Open Library response"
            );
        }

        List<ExternalEntity> entities = new ArrayList<>();
        for (JsonNode doc : docs) {
            if (!doc.isObject()) {
                throw new ExternalSourceException(
                        ExternalSourceException.Kind.INVALID_RESPONSE,
                        "Invalid docs entry in Open Library response"
                );
            }
            String key = textValue(doc, "key");
            if (key == null || key.isBlank()) {
                continue;
            }
            String id = extractId(key);
            String title = textValue(doc, "title");
            String label = (title == null || title.isBlank()) ? id : title;

            Map<String, List<String>> properties = new LinkedHashMap<>();
            List<String> authors = textList(doc.path("author_name"));
            if (!authors.isEmpty()) {
                properties.put(AUTHOR_PROPERTY, authors);
            }
            JsonNode year = doc.path("first_publish_year");
            if (year.isIntegralNumber()) {
                properties.put(FIRST_PUBLISH_YEAR_PROPERTY, List.of(Integer.toString(year.intValue())));
            }

            entities.add(new ExternalEntity(id, label, "", properties));
        }
        return entities;
    }

    private static String textValue(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isString() ? value.stringValue() : null;
    }

    private static List<String> textList(JsonNode node) {
        if (!node.isArray()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (JsonNode item : node) {
            if (item.isString() && !item.stringValue().isBlank()) {
                values.add(item.stringValue());
            }
        }
        return List.copyOf(values);
    }

    private static String extractId(String keyOrId) {
        int slash = keyOrId.lastIndexOf('/');
        return slash >= 0 ? keyOrId.substring(slash + 1) : keyOrId;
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
}