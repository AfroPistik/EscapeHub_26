package com.team.external;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ψεύτικη πηγή για tests (και για το Squad 2): δεν καλεί κανένα API.
 * Δεν είναι Spring bean, άρα δεν μπαίνει μόνη της στο μητρώο· τη δίνεις εσύ στο test.
 * Δεν είναι thread-safe, προορίζεται για απλά tests.
 *
 * <pre>
 * MockExternalSource wikidata = new MockExternalSource("wikidata")
 *         .respondWith(query, List.of(entity));
 * ExternalSourceRegistry registry = new ExternalSourceRegistry(List.of(wikidata));
 * </pre>
 */
public final class MockExternalSource implements ExternalSource {

    /** Σταθερή ημερομηνία ώστε τα tests να είναι ντετερμινιστικά. */
    public static final Instant FIXED_TIME = Instant.parse("2026-01-01T00:00:00Z");

    private final String name;
    private final Map<ExternalQuery, ExternalResult> responses = new HashMap<>();
    private final List<ExternalQuery> calls = new ArrayList<>();
    private ExternalSourceException failure;

    public MockExternalSource(String name) {
        this.name = name;
    }

    /** Για αυτό το ερώτημα επιστρέφει αυτές τις οντότητες. */
    public MockExternalSource respondWith(ExternalQuery query, List<ExternalEntity> entities) {
        responses.put(query, new ExternalResult(name, query, entities, FIXED_TIME));
        return this;
    }

    /** Κάθε επόμενη αναζήτηση πετάει αυτό το σφάλμα (π.χ. TIMEOUT). */
    public MockExternalSource failWith(ExternalSourceException error) {
        this.failure = error;
        return this;
    }

    /** Τα ερωτήματα που έχουν γίνει μέχρι τώρα, με τη σειρά. */
    public List<ExternalQuery> calls() {
        return List.copyOf(calls);
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public ExternalResult lookup(ExternalQuery query) {
        calls.add(query);
        if (failure != null) {
            throw failure;
        }
        ExternalResult response = responses.get(query);
        return response != null ? response : ExternalResult.empty(name, query, FIXED_TIME);
    }
}