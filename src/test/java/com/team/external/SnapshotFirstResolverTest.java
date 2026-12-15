package com.team.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.util.ArrayList;
import com.team.external.SnapshotFirstResolver.LiveCheck;
import com.team.external.SnapshotFirstResolver.LiveStatus;
import com.team.external.SnapshotFirstResolver.Origin;
import com.team.external.SnapshotFirstResolver.Resolution;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** E5-S6: η σωστή απάντηση προέρχεται από το snapshot και δεν αλλάζει με τη ζωντανή απάντηση. */
class SnapshotFirstResolverTest {

    private static final String PUZZLE_ID = "book-prometheus";
    private static final ExternalQuery BOOK_QUERY =
            new ExternalQuery(ExternalQueryType.BOOK, "The Modern Prometheus");

    private final ObjectMapper mapper = JsonMapper.builder().build();
    private final SnapshotStore store = new ClasspathSnapshotStore(mapper);

    private static ExternalEntity book(String author, String year) {
        return new ExternalEntity("live-1", "Frankenstein", "",
                Map.of("author", List.of(author), "firstPublishYear", List.of(year)));
    }

    private SnapshotFirstResolver resolverWith(MockExternalSource live) {
        return new SnapshotFirstResolver(store, new ExternalSourceRegistry(List.of(live)));
    }

    @Test
    void changingTheLiveAnswerDoesNotChangeTheCorrectAnswer() {
        MockExternalSource live = new MockExternalSource("openlibrary")
                .respondWith(BOOK_QUERY, List.of(book("Mary Shelley", "1818")));
        SnapshotFirstResolver resolver = resolverWith(live);

        Resolution before = resolver.resolve(PUZZLE_ID);
        live.respondWith(BOOK_QUERY, List.of(book("Someone Else", "1999")));
        Resolution after = resolver.resolve(PUZZLE_ID);

        assertThat(before.origin()).isEqualTo(Origin.SNAPSHOT);
        assertThat(after.origin()).isEqualTo(Origin.SNAPSHOT);
        assertThat(after.result()).isEqualTo(before.result());
        ExternalEntity correct = after.result().first().orElseThrow();
        assertThat(correct.values("author")).containsExactly("Mary Shelley");
        assertThat(correct.values("firstPublishYear")).containsExactly("1818");
        assertThat(live.calls()).as("η ζωντανή πηγή δεν καλείται για τη σωστή απάντηση").isEmpty();
    }

    @Test
    void failingLiveSourceDoesNotAffectTheCorrectAnswer() {
        MockExternalSource live = new MockExternalSource("openlibrary")
                .failWith(new ExternalSourceException(ExternalSourceException.Kind.TIMEOUT, "timeout"));

        Resolution resolution = resolverWith(live).resolve(PUZZLE_ID);

        assertThat(resolution.origin()).isEqualTo(Origin.SNAPSHOT);
        assertThat(resolution.result().first().orElseThrow().values("author")).containsExactly("Mary Shelley");
    }

    @Test
    void liveCheckReportsMatchWhenLiveEqualsSnapshot() {
        ExternalResult snapshot = store.forPuzzle(PUZZLE_ID).orElseThrow();
        MockExternalSource live = new MockExternalSource("openlibrary")
                .respondWith(BOOK_QUERY, snapshot.entities());

        LiveCheck check = resolverWith(live).checkAgainstLive(PUZZLE_ID);

        assertThat(check.status()).isEqualTo(LiveStatus.MATCH);
    }

    @Test
    void liveCheckReportsDriftButNeverChangesTheResolution() {
        MockExternalSource live = new MockExternalSource("openlibrary")
                .respondWith(BOOK_QUERY, List.of(book("Someone Else", "1999")));
        SnapshotFirstResolver resolver = resolverWith(live);

        LiveCheck check = resolver.checkAgainstLive(PUZZLE_ID);

        assertThat(check.status()).isEqualTo(LiveStatus.DIFFERS);
        assertThat(check.live().first().orElseThrow().values("author")).containsExactly("Someone Else");
        assertThat(resolver.resolve(PUZZLE_ID).result()).isEqualTo(store.forPuzzle(PUZZLE_ID).orElseThrow());
    }

    @Test
    void liveCheckIsUnavailableWhenTheSourceFails() {
        MockExternalSource live = new MockExternalSource("openlibrary")
                .failWith(new ExternalSourceException(ExternalSourceException.Kind.UPSTREAM_ERROR, "down"));

        LiveCheck check = resolverWith(live).checkAgainstLive(PUZZLE_ID);

        assertThat(check.status()).isEqualTo(LiveStatus.UNAVAILABLE);
        assertThat(check.live()).isNull();
    }

    @Test
    void fallsBackToLiveOnlyWhenThereIsNoSnapshot() {
        ExternalQuery query = new ExternalQuery(ExternalQueryType.BOOK, "Dracula");
        MockExternalSource live = new MockExternalSource("openlibrary")
                .respondWith(query, List.of(book("Bram Stoker", "1897")));

        Resolution resolution = resolverWith(live).resolve("puzzle-without-snapshot", "openlibrary", query);

        assertThat(resolution.origin()).isEqualTo(Origin.LIVE_FALLBACK);
        assertThat(resolution.result().first().orElseThrow().values("author")).containsExactly("Bram Stoker");
    }

    @Test
    void missingSnapshotWithoutFallbackIsADataError() {
        SnapshotFirstResolver resolver = resolverWith(new MockExternalSource("openlibrary"));

        assertThatThrownBy(() -> resolver.resolve("puzzle-without-snapshot"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("puzzle-without-snapshot");
    }

    @Test
    void liveFailureDuringFallbackIsPropagated() {
        MockExternalSource live = new MockExternalSource("openlibrary")
                .failWith(new ExternalSourceException(ExternalSourceException.Kind.TIMEOUT, "timeout"));
        SnapshotFirstResolver resolver = resolverWith(live);

        assertThatThrownBy(() -> resolver.resolve("puzzle-without-snapshot", "openlibrary", BOOK_QUERY))
                .isInstanceOf(ExternalSourceException.class);
    }

    @Test
    void storeReadsExistingSnapshotsAndRejectsUnsafeIds() {
        assertThat(store.forPuzzle("portrait-spouse")).isPresent();
        assertThat(store.forPuzzle("does-not-exist")).isEmpty();
        assertThatThrownBy(() -> store.forPuzzle("../application"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void liveCheckIgnoresEntitiesTheSnapshotDoesNotKnow() {
        ExternalResult snapshot = store.forPuzzle(PUZZLE_ID).orElseThrow();
        List<ExternalEntity> liveEntities = new ArrayList<>(snapshot.entities());
        liveEntities.add(book("Someone Else", "1999"));
        MockExternalSource live = new MockExternalSource("openlibrary").respondWith(BOOK_QUERY, liveEntities);

        LiveCheck check = resolverWith(live).checkAgainstLive(PUZZLE_ID);

        assertThat(check.status()).isEqualTo(LiveStatus.MATCH);
    }

    @Test
    void malformedSnapshotFailsWithThePuzzleIdInTheMessage() {
        SnapshotStore broken = new ClasspathSnapshotStore(mapper, "snapshots-invalid/");

        assertThatThrownBy(() -> broken.forPuzzle("broken"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("broken");
    }
}